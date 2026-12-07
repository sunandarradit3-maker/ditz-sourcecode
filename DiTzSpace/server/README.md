# DiTz Space API

Node.js 22+, Express and SQLite API for device-bound licensing and profile sync.

## Run locally
```sh
cp .env.example .env
npm install
npm test
npm start
```

Set `VIP_VOUCHERS` to comma-separated, high-entropy, single-use codes before starting the server. The server stores only SHA-256 hashes of voucher codes and device bearer tokens. Use HTTPS in production and restrict `CORS_ORIGIN`; do not expose the SQLite data directory.

## Endpoints
- `GET /health`
- `POST /api/device/register` — JSON `{"deviceId":"..." }`; returns a bearer token once. A device ID cannot be re-registered to recover a lost token.
- `POST /api/vip/redeem` — authenticated JSON `{"code":"..." }`.
- `GET /api/vip/status` — authenticated entitlement status.
- `POST /api/profiles/sync` — authenticated JSON `{"packageName":"com.vendor.game","profile":{...}}`.
- `GET /api/profiles/sync` — list profiles for the authenticated device.

Authenticated requests must include `X-Device-Id` and `Authorization: Bearer <token>`. Device binding is an account-control mechanism, not a substitute for platform attestation. The Android client must retain its token securely and use an HTTPS API origin.

## Automated verification
The repository GitHub Actions workflow runs `npm test` on Node.js 22 before building the Android app. The backend test starts an isolated SQLite-backed API instance and checks registration, one-time VIP activation, status retrieval, and profile synchronization.
