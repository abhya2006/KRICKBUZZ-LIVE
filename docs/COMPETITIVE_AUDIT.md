# Competitive Audit — KRICKBUZZ LIVE

Audit basis: repository at `3e18fee` plus local provider-priority changes and read-only production checks on 24 December 2026. Findings distinguish code/test evidence from the public deployment. No production writes were performed.

## Critical issues

### Public latency passed one run; repeatability and larger scale remain open

- **Evidence:** the latest read-only public run delivered four consecutive balls to all 50 clients with a maximum server-adjusted lag of 390 ms and a maximum first-to-last spread of 126 ms. An earlier post-deploy run measured 403 ms / 225 ms. The public 50-client check passed in these runs; this does not prove every future run or larger client counts.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/stream/DeliverySocketHandler.java` (`dispatch`, `reconcile`, `dispatchThrough`, `send`); deployment sizing in `render.yaml`.
- **Reproduction:** from `frontend`, run `npm run test:live` against the submitted URL after the deployment is warm. The script checks four consecutive deliveries across 50 sockets.
- **Recommended fix:** continue repeatable checks under normal and busy production conditions. Add deployed CPU and database pool measurements before making larger-scale claims.
- **Verification:** require each ball's server-adjusted arrival lag and first-to-last client spread <= 1,000 ms in repeatable runs.

The updated local load harness has measured 50 clients at 77 ms max and 100 clients at 658 ms max in warm runs. One later 250-client local run reached 1,540 ms max and failed; one 500-client local run reached 686 ms max. A separate first 50-client run immediately after startup reached 1,436 ms max. These variable local runs are not a production guarantee; 250-client behavior remains a known capacity concern.

## High-priority issues

### Real AI output is not currently proven on the live link

- **Evidence:** live Ask the Match returned verified PostgreSQL facts and explicitly said AI wording was unavailable. The provider status endpoint reported Groq configured, but configured does not mean a successful request.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/ai/AskService.java` (`answer`), `backend/src/main/java/com/krickbuzz/live/ai/CommentaryWorker.java` (`processBatch`), `backend/src/main/java/com/krickbuzz/live/ai/GeminiClient.java` (`templates`, `requestTemplates`).
- **Reproduction:** call `GET /api/ai/status`, `POST /api/matches/demo/ask`, and inspect `GET /api/matches/demo/commentary` during a live deployment with the configured provider key. Check `DONE` versus `FALLBACK` statuses.
- **Recommended fix:** configure a valid provider key and distinct fallback provider/model in the backend secret store, then verify successful provider responses and failover. Do not treat database fallback wording as AI output.
- **Verification:** provider-backed tests show a `DONE` commentary line and natural-language response; separately force rate limit/timeout and verify clearly labeled grounded fallback behavior.

### Authenticated public write flows were not run

- **Evidence:** the latest public smoke check skipped fan login because disposable `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` were not supplied. No production prediction or chat write was attempted. CI's disposable PostgreSQL/Redis integration test verifies signup, login, invalid-password rejection, role-injection rejection, FAN denial from ADMIN routes, prediction uniqueness/scoring and chat persistence/moderation/rate-limit/broadcast.
- **Affected code:** `frontend/scripts/live-smoke-check.mjs` (conditional authenticated flow), `backend/src/main/java/com/krickbuzz/live/controller/AuthController.java`, `PredictionController.java`, and `ChatController.java`.
- **Reproduction:** run the read-only live script with a disposable FAN account; use `LIVE_ALLOW_WRITES=true` only if leaving a labelled chat message and one prediction in production is acceptable.
- **Recommended fix:** configure a disposable FAN test account and run the authenticated read-only checks. Use the local PostgreSQL integration test for write/broadcast checks unless production writes are explicitly approved.
- **Verification:** login succeeds, the FAN receives 403 on ADMIN control, and local integration tests verify prediction uniqueness and authenticated chat broadcast.

## Medium-priority issues

### Provider priority is implemented; exponential retry remains absent

- **Evidence:** the client now supports ordered Groq, Gemini and OpenAI candidates and attempts later configured providers after a quota, timeout, server or invalid-response failure. A provider is skipped when its key or model is absent. The active provider tracks rate-limit/cooldown state; bounded exponential retry is not implemented. The production Groq key currently returns HTTP 429 and no other provider key is configured.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/ai/GeminiClient.java` (`configuredBackups`, `activeProvider`, `templates`, `requestTemplates`) and `backend/src/main/java/com/krickbuzz/live/controller/AiStatusController.java`.
- **Recommended fix:** configure a valid backup provider key and model in the backend secret store. If transient 5xx/timeout retry is added, keep attempts bounded and do not retry 429 before the provider reset window.
- **Verification:** unit tests assert priority order, 429/503 failover, preserved verified facts and sanitized provider status; production provider success is still unverified.

### Comment latency remains provider-dependent

- **Evidence:** the queue is asynchronous, but external provider response time and quota are variable. The local change sets the queue poll default to one second and frontend refresh to 1.5 seconds; it does not guarantee an AI response within either interval.
- **Affected code:** `backend/src/main/resources/application.yml` (`app.ai.commentary-batch-delay`), `CommentaryWorker.java`, and `frontend/src/components/LiveScoreboard.tsx`.
- **Recommended fix:** monitor queue age and provider latency, set provider quotas, and keep score delivery independent of AI.
- **Verification:** measure persisted ball-to-commentary latency at a real provider and verify scoreboard p95 independently.

### Production Redis cross-instance delivery is not verified

- **Evidence:** Redis Pub/Sub is implemented and included in `render.yaml`; CI exercises the integration suite with Redis. The public smoke test does not expose a Redis-connected health signal, and earlier deployment logs reported Redis connection failures. The local 50-client result is single-instance evidence.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/stream/RedisDeliveryBus.java`, `RedisListenerStarter.java`, `DeliverySignalPublisher.java`, and `render.yaml`.
- **Recommended fix:** expose sanitized Redis listener readiness and run a two-instance test with clients split across both instances. Keep PostgreSQL replay enabled as the recovery path.
- **Verification:** publish one committed delivery through instance A; prove clients on A and B each get it once and in order, then reconnect and verify replay.

### Integration suite is conditional in a plain local Maven run

- **Evidence:** `./mvnw test` skips `DeliveryStreamIntegrationTest` and `GeminiLiveIntegrationTest` unless their environment gates are enabled. A disposable-PostgreSQL run of `DeliveryStreamIntegrationTest` passed locally; the Gemini test needs a real key.
- **Affected code:** both integration test classes and `.github/workflows/ci.yml`.
- **Recommended fix:** keep the PostgreSQL/Redis integration test enabled in CI. Run provider-backed integration only with an approved key and budget, not on untrusted pull requests.
- **Verification:** review Surefire reports for skipped count; the CI integration test should run with `RUN_ENGINE_INTEGRATION=true` and fresh services.

## Verified commands and results

```powershell
cd backend
.\mvnw.cmd -B -ntp test
```

- Passed in the latest local run: 55 tests, 0 failures, 2 skipped (database integration and real Gemini integration). CI separately runs PostgreSQL/Redis integration with `RUN_ENGINE_INTEGRATION=true`.

```powershell
$env:RUN_ENGINE_INTEGRATION='true'
$env:DB_URL='jdbc:postgresql://localhost:55432/krickbuzz'
$env:DB_USERNAME='krickbuzz'
$env:DB_PASSWORD='krickbuzz'
.\mvnw.cmd -B -ntp -Dtest=DeliveryStreamIntegrationTest test
```

- Passed: 1 PostgreSQL integration test; its strict local 50-client maximum was 127 ms, authenticated chat broadcast measured 112 ms, and signup/login plus role-injection and invalid-password cases passed. This is local evidence only.

```powershell
cd frontend
npm run build
npm run test:pwa
npm audit --audit-level=high
npm run test:live
```

- Passed: production build, PWA checks (3/3), and npm high-severity audit (0 findings).
- Latest public live smoke: health, demo match/scorecard, replay, Ask contract/refusal, prediction/leaderboard/chat reads, unauthenticated ADMIN rejection, 50-client delivery and reconnect replay passed. Four consecutive balls reached all 50 clients with maximum server-adjusted lag **390 ms** and maximum first-to-last spread **126 ms**. FAN login remains skipped without disposable credentials. AI status returned configured Groq with HTTP 429, zero remaining requests and no recorded successful request; Ask explicitly returned verified facts with AI wording unavailable.
- Vercel checks: `/matches/demo` returned the React shell, its JS bundle returned HTTP 200 with generic player art and haptics code, and Vercel `/api/health` rewrote to Render and returned `{"status":"ok"}`.
- The current CI run passed backend unit and PostgreSQL/Redis integration tests, frontend dependency audit, TypeScript/production build and PWA checks. The Maven CVE step emits a notice and skips the scan when `NVD_API_KEY` is not configured.

The GitHub workflow runs a Maven dependency CVE scan only when the repository secret `NVD_API_KEY` is configured. Without that secret it emits an explicit notice and skips the Maven scan; `npm audit` still runs on every CI verification.

## Deployment reliability

`docker compose up -d postgres redis` was verified after using non-conflicting host ports. Production is serving the Vercel frontend and Render API, and the public 50-client latency check passed in the latest run. Real AI wording remains blocked by the provider's current 429 quota state; production cross-instance Redis readiness remains unverified.
