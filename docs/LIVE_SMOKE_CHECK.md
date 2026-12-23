# Live smoke check

Run this from the `frontend` directory with Node.js 22:

```powershell
npm run test:live
```

The default target is `https://krickbuzz-live.vercel.app`. The script checks the health contract, demo match and scorecard, database sequence replay, Ask the Match response, prediction/leaderboard/chat read APIs, unauthenticated ADMIN rejection, delivery fanout to 50 live WebSocket clients, and reconnect replay order. Its fanout p95 is the time spread from the first of 50 clients receiving a sequence to the 95th client receiving that same sequence; it excludes the simulator's wait until the next ball. It is read-only: it does not create an account, prediction, chat message or delivery.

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

`AI provider readiness` reports `WARN` when the provider is rate-limited. The Ask contract still checks that the server returns a non-empty answer grounded in stored data; a verified-data fallback is labelled as such and does not count as AI-generated wording.

For local service-worker cache tests, run `npm run test:pwa`. For the PostgreSQL integration suite (including local 50-client fanout, ball scoring, reconnect and chat broadcasting), use a fresh disposable database and follow the `RUN_ENGINE_INTEGRATION` instructions in [README.md](../README.md).
