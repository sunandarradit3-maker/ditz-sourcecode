import express from "express";
import helmet from "helmet";
import cors from "cors";
import rateLimit from "express-rate-limit";
import Database from "better-sqlite3";
import { createHash, randomBytes, timingSafeEqual } from "node:crypto";
import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { z } from "zod";

const PORT = Number(process.env.PORT || 3000);
const DB_PATH = resolve(process.env.DATABASE_PATH || "./data/ditz-space.sqlite");
mkdirSync(dirname(DB_PATH), { recursive: true });
const db = new Database(DB_PATH);
db.pragma("journal_mode = WAL");
db.pragma("foreign_keys = ON");
db.exec(`
CREATE TABLE IF NOT EXISTS devices (
  device_id TEXT PRIMARY KEY, token_hash TEXT NOT NULL,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_seen_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS vouchers (
  code_hash TEXT PRIMARY KEY, redeemed_by TEXT, redeemed_at TEXT,
  FOREIGN KEY(redeemed_by) REFERENCES devices(device_id)
);
CREATE TABLE IF NOT EXISTS vip_entitlements (
  device_id TEXT PRIMARY KEY, active INTEGER NOT NULL DEFAULT 1,
  activated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, expires_at TEXT,
  FOREIGN KEY(device_id) REFERENCES devices(device_id)
);
CREATE TABLE IF NOT EXISTS game_profiles (
  device_id TEXT NOT NULL, package_name TEXT NOT NULL, profile_json TEXT NOT NULL,
  updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(device_id, package_name),
  FOREIGN KEY(device_id) REFERENCES devices(device_id)
);
`);

const hash = value => createHash("sha256").update(value).digest("hex");
const insertVoucher = db.prepare("INSERT OR IGNORE INTO vouchers(code_hash) VALUES (?)");
for (const code of (process.env.VIP_VOUCHERS || "").split(",").map(v => v.trim()).filter(Boolean)) insertVoucher.run(hash(code));

const app = express();
app.disable("x-powered-by");
app.use(helmet());
app.use(cors({ origin: process.env.CORS_ORIGIN || "*", methods: ["GET", "POST"], allowedHeaders: ["Content-Type", "Authorization", "X-Device-Id"] }));
app.use(express.json({ limit: "128kb" }));
app.use(rateLimit({ windowMs: 60_000, limit: 90, standardHeaders: "draft-7", legacyHeaders: false }));

const deviceSchema = z.object({ deviceId: z.string().min(8).max(128) });
const redeemSchema = z.object({ code: z.string().min(8).max(128) });
const profileSchema = z.object({
  packageName: z.string().regex(/^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$/).max(255),
  profile: z.record(z.unknown()).refine(v => Buffer.byteLength(JSON.stringify(v)) <= 24_000)
});

function authenticate(req, res, next) {
  const deviceId = String(req.header("x-device-id") || "");
  const token = String(req.header("authorization") || "").replace(/^Bearer\s+/i, "");
  if (!deviceId || !token) return res.status(401).json({ error: "DEVICE_AUTH_REQUIRED" });
  const row = db.prepare("SELECT token_hash FROM devices WHERE device_id = ?").get(deviceId);
  if (!row) return res.status(401).json({ error: "DEVICE_NOT_REGISTERED" });
  const actual = Buffer.from(hash(token), "hex");
  const expected = Buffer.from(row.token_hash, "hex");
  if (actual.length !== expected.length || !timingSafeEqual(actual, expected)) return res.status(401).json({ error: "INVALID_DEVICE_TOKEN" });
  db.prepare("UPDATE devices SET last_seen_at = CURRENT_TIMESTAMP WHERE device_id = ?").run(deviceId);
  req.deviceId = deviceId;
  next();
}

app.get("/health", (_req, res) => res.json({ ok: true, service: "ditz-space-api", version: "1.0.0" }));

app.post("/api/device/register", (req, res) => {
  const parsed = deviceSchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: "INVALID_DEVICE_ID" });
  const deviceId = parsed.data.deviceId;
  if (db.prepare("SELECT 1 FROM devices WHERE device_id = ?").get(deviceId)) {
    return res.status(409).json({ error: "DEVICE_ALREADY_REGISTERED", message: "Device is already bound; retain its original token." });
  }
  const token = randomBytes(32).toString("base64url");
  db.prepare("INSERT INTO devices(device_id, token_hash) VALUES (?, ?)").run(deviceId, hash(token));
  res.status(201).json({ deviceId, token, created: true });
});

app.post("/api/vip/redeem", authenticate, (req, res) => {
  const parsed = redeemSchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: "INVALID_REDEEM_REQUEST" });
  const voucher = db.prepare("SELECT code_hash, redeemed_by FROM vouchers WHERE code_hash = ?").get(hash(parsed.data.code));
  if (!voucher) return res.status(404).json({ error: "VOUCHER_NOT_FOUND" });
  if (voucher.redeemed_by && voucher.redeemed_by !== req.deviceId) return res.status(409).json({ error: "VOUCHER_ALREADY_REDEEMED" });
  try {
    db.transaction(() => {
      const result = db.prepare("UPDATE vouchers SET redeemed_by = ?, redeemed_at = CURRENT_TIMESTAMP WHERE code_hash = ? AND redeemed_by IS NULL").run(req.deviceId, voucher.code_hash);
      if (result.changes === 0 && voucher.redeemed_by !== req.deviceId) throw new Error("VOUCHER_ALREADY_REDEEMED");
      db.prepare("INSERT INTO vip_entitlements(device_id, active) VALUES (?, 1) ON CONFLICT(device_id) DO UPDATE SET active = 1").run(req.deviceId);
    })();
  } catch (error) {
    if (error.message === "VOUCHER_ALREADY_REDEEMED") return res.status(409).json({ error: "VOUCHER_ALREADY_REDEEMED" });
    throw error;
  }
  res.json({ active: true, deviceId: req.deviceId });
});

app.get("/api/vip/status", authenticate, (req, res) => {
  const row = db.prepare("SELECT active, activated_at AS activatedAt, expires_at AS expiresAt FROM vip_entitlements WHERE device_id = ?").get(req.deviceId);
  const active = Boolean(row?.active) && (!row.expiresAt || Date.parse(row.expiresAt) > Date.now());
  res.json({ deviceId: req.deviceId, active, activatedAt: row?.activatedAt ?? null, expiresAt: row?.expiresAt ?? null });
});

app.post("/api/profiles/sync", authenticate, (req, res) => {
  const parsed = profileSchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ error: "INVALID_PROFILE" });
  const { packageName, profile } = parsed.data;
  db.prepare(`INSERT INTO game_profiles(device_id, package_name, profile_json, updated_at)
    VALUES (?, ?, ?, CURRENT_TIMESTAMP)
    ON CONFLICT(device_id, package_name) DO UPDATE SET profile_json = excluded.profile_json, updated_at = CURRENT_TIMESTAMP`)
    .run(req.deviceId, packageName, JSON.stringify(profile));
  res.json({ synced: true, packageName });
});

app.get("/api/profiles/sync", authenticate, (req, res) => {
  const rows = db.prepare("SELECT package_name AS packageName, profile_json AS profile, updated_at AS updatedAt FROM game_profiles WHERE device_id = ? ORDER BY package_name").all(req.deviceId);
  res.json({ profiles: rows.map(row => ({ ...row, profile: JSON.parse(row.profile) })) });
});

app.use((err, _req, res, _next) => {
  console.error(err);
  res.status(500).json({ error: "INTERNAL_SERVER_ERROR" });
});
const server = app.listen(PORT, "0.0.0.0", () => console.log(`DiTz Space API listening on :${PORT}`));
function shutdown() { server.close(() => { db.close(); process.exit(0); }); }
process.on("SIGTERM", shutdown);
process.on("SIGINT", shutdown);
