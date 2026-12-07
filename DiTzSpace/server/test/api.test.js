import test from "node:test";
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { setTimeout as delay } from "node:timers/promises";

test("health, device binding, voucher redemption and profile sync", async t => {
  const dir = mkdtempSync(join(tmpdir(), "ditz-space-"));
  const port = 31000 + Math.floor(Math.random() * 10000);
  const child = spawn(process.execPath, ["src/index.js"], {
    cwd: new URL("..", import.meta.url),
    env: { ...process.env, PORT: String(port), DATABASE_PATH: join(dir, "test.sqlite"), VIP_VOUCHERS: "TEST-VOUCHER-0001" },
    stdio: "ignore"
  });
  t.after(() => { child.kill("SIGTERM"); rmSync(dir, { recursive: true, force: true }); });
  const base = `http://127.0.0.1:${port}`;
  let healthy = false;
  for (let i = 0; i < 50; i++) {
    try { const r = await fetch(base + "/health"); if (r.ok) { healthy = true; break; } } catch {}
    await delay(100);
  }
  assert.equal(healthy, true);
  const registration = await fetch(base + "/api/device/register", {
    method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ deviceId: "test-device-0001" })
  });
  assert.equal(registration.status, 201);
  const credentials = await registration.json();
  const headers = { "content-type": "application/json", "x-device-id": credentials.deviceId, authorization: `Bearer ${credentials.token}` };
  const redeemed = await fetch(base + "/api/vip/redeem", { method: "POST", headers, body: JSON.stringify({ code: "TEST-VOUCHER-0001" }) });
  assert.equal(redeemed.status, 200);
  const status = await fetch(base + "/api/vip/status", { headers });
  assert.equal((await status.json()).active, true);
  const profile = await fetch(base + "/api/profiles/sync", {
    method: "POST", headers, body: JSON.stringify({ packageName: "com.example.game", profile: { mode: "performance", fps: 60 } })
  });
  assert.equal(profile.status, 200);
});
