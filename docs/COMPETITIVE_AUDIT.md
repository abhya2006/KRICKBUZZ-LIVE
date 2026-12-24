# Competitive Audit — KRICKBUZZ LIVE

Audit basis: local repository at commit `99a4f8d` plus uncommitted local verification fixes on 24 December 2026. Findings distinguish code/test evidence from the public deployment. No production writes were performed.

## Critical issues

### Public 50-client latency is not yet reliably measured

- **Evidence:** one read-only run reported 9,294 ms, but a subsequent run found the local client clock behind the server clock. That makes the old absolute-lag measurement unreliable. The subsequent run's initial app/health/scorecard checks passed and reconnect replay passed. No valid public 50-client latency result is available yet.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/stream/DeliverySocketHandler.java` (`dispatch`, `reconcile`, `dispatchThrough`, `send`); deployment sizing in `render.yaml`.
- **Reproduction:** from `frontend`, run `npm run test:live` against the submitted URL after the deployment is warm. The script checks four consecutive deliveries across 50 sockets.
- **Recommended fix:** deploy the health clock header and calibrated smoke script in this revision, then measure Render CPU, database pool saturation and delivery timestamps in the same run. The local integration test measured 108 ms p95 but cannot prove the public deployment meets the limit.
- **Verification:** require the public 50-client smoke check to pass with each server-adjusted arrival lag and first-to-last client spread <= 1,000 ms and no timed-out health/scorecard requests.

The updated local load harness has measured 50 clients at 77 ms max and 100 clients at 658 ms max in warm runs. One later 250-client local run reached 1,540 ms max and failed; one 500-client local run reached 686 ms max. A separate first 50-client run immediately after startup reached 1,436 ms max. These variable local runs are not a production guarantee; 250-client behavior remains a known capacity concern.

## High-priority issues

### Real AI output is not currently proven on the live link

- **Evidence:** live Ask the Match returned verified PostgreSQL facts and explicitly said AI wording was unavailable. The provider status endpoint reported Groq configured, but configured does not mean a successful request.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/ai/AskService.java` (`answer`), `backend/src/main/java/com/krickbuzz/live/ai/CommentaryWorker.java` (`processBatch`), `backend/src/main/java/com/krickbuzz/live/ai/GeminiClient.java` (`templates`, `requestTemplates`).
- **Reproduction:** call `GET /api/ai/status`, `POST /api/matches/demo/ask`, and inspect `GET /api/matches/demo/commentary` during a live deployment with the configured provider key. Check `DONE` versus `FALLBACK` statuses.
- **Recommended fix:** configure a valid provider key and distinct fallback provider/model in the backend secret store, then verify successful provider responses and failover. Do not treat database fallback wording as AI output.
- **Verification:** provider-backed tests show a `DONE` commentary line and natural-language response; separately force rate limit/timeout and verify clearly labeled grounded fallback behavior.

### Authenticated public write flows were not run

- **Evidence:** the latest public smoke check skipped fan login because disposable `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` were not supplied. No production prediction or chat write was attempted.
- **Affected code:** `frontend/scripts/live-smoke-check.mjs` (conditional authenticated flow), `backend/src/main/java/com/krickbuzz/live/controller/AuthController.java`, `PredictionController.java`, and `ChatController.java`.
- **Reproduction:** run the read-only live script with a disposable FAN account; use `LIVE_ALLOW_WRITES=true` only if leaving a labelled chat message and one prediction in production is acceptable.
- **Recommended fix:** configure a disposable FAN test account and run the authenticated read-only checks. Use the local PostgreSQL integration test for write/broadcast checks unless production writes are explicitly approved.
- **Verification:** login succeeds, the FAN receives 403 on ADMIN control, and local integration tests verify prediction uniqueness and authenticated chat broadcast.

## Medium-priority issues

### AI provider retry/failover coverage is narrower than a resilient multi-provider orchestrator

- **Evidence:** the current provider client supports a primary plus one configured backup, and switches for missing key/rate limit. Generic 5xx and timeouts do not have the same explicit retry/circuit-breaker policy.
- **Affected code:** `backend/src/main/java/com/krickbuzz/live/ai/GeminiClient.java` (`activeProvider`, `templates`, `requestTemplates`).
- **Recommended fix:** add bounded timeout/5xx retry policy and circuit-breaker state, plus unit tests for provider failover and invalid responses. Preserve the current verified database fallback.
- **Verification:** mocked 429, 5xx, timeout, and malformed JSON tests must assert provider selection and that returned statistics exactly match the verified facts.

### Comment latency remains provider-dependent

- **Evidence:** the queue is asynchronous, but external provider response time and quota are variable. The local change sets the queue poll default to one second and frontend refresh to 1.5 seconds; it does not guarantee an AI response within either interval.
- **Affected code:** `backend/src/main/resources/application.yml` (`app.ai.commentary-batch-delay`), `CommentaryWorker.java`, and `frontend/src/components/LiveScoreboard.tsx`.
- **Recommended fix:** monitor queue age and provider latency, set provider quotas, and keep score delivery independent of AI.
- **Verification:** measure persisted ball-to-commentary latency at a real provider and verify scoreboard p95 independently.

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

- Passed: 50 tests, 0 failures, 2 skipped (database integration and real Gemini integration).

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
- Public live smoke: initial request timeouts occurred in one run; the next run passed health/data reads and reconnect replay. The prior reported 9,294 ms is invalidated by client/server clock skew. Public 50-client latency is therefore **unverified**, authenticated checks skipped without credentials, and AI status warned that Groq was rate-limited.

The GitHub workflow runs a Maven dependency CVE scan only when the repository secret `NVD_API_KEY` is configured. Without that secret it emits an explicit notice and skips the Maven scan; `npm audit` still runs on every CI verification.

## Deployment reliability

`docker compose up -d postgres redis` was verified after using a non-conflicting host PostgreSQL port. The existing Docker Compose file previously required the Grafana password during interpolation even when only PostgreSQL was requested; it now defers that check to starting the Grafana profile. Production deployment reliability remains conditional on the public live latency test and provider credentials.
