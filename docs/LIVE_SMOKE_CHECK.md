# Live smoke check

Run this from the `frontend` directory with Node.js 22:

```powershell
npm run test:live
```

The default target is `https://krickbuzz-api.onrender.com`. For the submitted Vercel app, set the HTTP origin and the direct Render WebSocket origin separately. Vercel serves the frontend and rewrites `/api`; the browser connects its live socket directly to Render so the WebSocket upgrade is not routed through a serverless rewrite:

```powershell
$env:LIVE_BASE_URL = "https://krickbuzz-live.vercel.app"
$env:LIVE_WS_URL = "https://krickbuzz-api.onrender.com"
npm run test:live
Remove-Item Env:LIVE_BASE_URL
Remove-Item Env:LIVE_WS_URL
```

For local production containers or a single origin, `LIVE_WS_URL` can be omitted. The script checks the health contract, scorecard, database replay, Ask the Match, prediction/leaderboard/chat read APIs, unauthenticated ADMIN rejection and reconnect replay. For four consecutive balls it requires every one of the 50 clients to receive each sequence within one second of its server timestamp and checks that the simulator produces a ball within three seconds. It calibrates clock skew from `X-Server-Time-Millis`, which is added without changing the health JSON contract. The default mode is read-only.

The fan account login and role check is optional. Create or use a disposable FAN account, then provide its credentials only to the local process:

```powershell
$env:LIVE_TEST_EMAIL = "your-test-fan@example.invalid"
$env:LIVE_TEST_PASSWORD = "your-test-password"
npm run test:live
Remove-Item Env:LIVE_TEST_EMAIL
Remove-Item Env:LIVE_TEST_PASSWORD
```

The script logs in and verifies that the resulting FAN token receives HTTP 403 from the ADMIN simulator endpoint. It does not print the password or token. Creating the test account is a separate action and leaves that account in the production database.

To also test an accepted prediction, duplicate rejection, chat persistence and chat WebSocket broadcast, opt in to production writes:

```powershell
$env:LIVE_TEST_EMAIL = "your-test-fan@example.invalid"
$env:LIVE_TEST_PASSWORD = "your-test-password"
$env:LIVE_ALLOW_WRITES = "true"
npm run test:live
Remove-Item Env:LIVE_TEST_EMAIL
Remove-Item Env:LIVE_TEST_PASSWORD
Remove-Item Env:LIVE_ALLOW_WRITES
```

This creates one prediction and one clearly labelled chat message in the live demo. They remain in PostgreSQL and chat history. Do not enable this mode during a real fan session unless those test records are acceptable.

`AI provider readiness` reports `WARN` if the active provider has no successful call, is unavailable or is rate-limited. Check fresh commentary entries for `DONE` and send a moderated message with a disposable account to confirm the deployed provider is processing live requests. The Ask contract accepts a labelled verified-data answer during provider outages.

For local service-worker cache tests, run `npm run test:pwa`. For the PostgreSQL integration suite (including local 50-client fanout, ball scoring, reconnect and chat broadcasting), use a fresh disposable database and follow the `RUN_ENGINE_INTEGRATION` instructions in [README.md](../README.md).
