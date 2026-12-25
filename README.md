# KRICKBUZZ LIVE

A cricket dashboard with a PostgreSQL-backed demo simulator, live delivery replay, prediction settlement and configurable OpenRouter/Groq/Gemini/OpenAI AI.

## Current status

The application has an always-live PostgreSQL demo match, JWT fan accounts, over predictions, a leaderboard, persistent moderated chat, Ask the Match, and server-enforced admin controls. See [Architecture](ARCHITECTURE.md) for the backend and WebSocket paths and [API reference](docs/API.md) for request/response contracts.

The Vercel client is an installable PWA. After opening the demo match online, the service worker caches the app shell and public demo scorecard/snapshot. Offline navigation can show saved score data; chat, predictions, and live updates require a network.

The [Vercel deployment](https://krickbuzz-live.vercel.app/) serves the app. The [Render deployment](https://krickbuzz-api.onrender.com) serves the API, [health endpoint](https://krickbuzz-api.onrender.com/api/health), database-backed simulator and WebSocket. The browser connects WebSockets directly to Render; Vercel handles the app and HTTP API rewrites. The [GitHub repository](https://github.com/abhya2006/KRICKBUZZ-LIVE) contains the build and deployment configuration.

### Live verification — 25 December 2026

| Check | Result |
|---|---|
| Vercel app and API health | Vercel app returned `200`; `GET /api/health` returned `200` and `{"status":"ok"}`. |
| Match data, scorecard and replay | Demo match, scorecard and player profile returned `200`; PostgreSQL replay returned ascending sequence numbers. |
| 50 live WebSocket clients | Four consecutive balls reached all 50 clients. Maximum server-adjusted delivery lag was **275 ms**; first-to-last client spread was **119 ms**. |
| Reconnect replay | Two balls missed during disconnect replayed in order, then the stream resumed at the next sequence. |
| Admin protection | Anonymous request to the admin simulator returned `401`. |
| Ask the Match | A top-scorer question returned a recorded scorer and runs. An unsupported future question returned a safe no-data answer. The smoke script's exact refusal-text assertion did not match this valid wording; see AI status below. |
| AI provider | OpenRouter and Groq reported `429` quota limits; Gemini also returned `429` during the check. Ask falls back to verified database facts and commentary falls back to clearly identified score-based text. AI-generated wording was not confirmed in this run. |
| Authenticated writes | FAN login, prediction/chat writes and live moderation were not tested against production because no disposable test FAN credentials were supplied. |

These are point-in-time results, not an uptime or sustained-load guarantee. Rerun `npm run test:live` for current results. Its default mode is read-only.

### CI and local verification — 25 December 2026

| Check | Result |
|---|---|
| Maven unit suite | 50 tests, 0 failures, 2 skipped external integration tests. |
| Disposable PostgreSQL integration | `DeliveryStreamIntegrationTest` passed with Flyway migrations, signup/login/role rejection, replay, scoring, prediction uniqueness, chat moderation/rate-limit/broadcast, and 50 local WebSocket clients; measured max delivery completion was 127 ms. |
| Frontend production build | Passed. |
| PWA checks | 3/3 passed. |
| npm high-severity audit | 0 vulnerabilities. |
| Current public 50-client run | Passed on the deployed Vercel/Render origins: 275 ms maximum server-adjusted lag and 119 ms maximum fanout spread. |
| GitHub Actions | Run `51773483641` passed backend PostgreSQL/Redis integration, dependency checks, frontend type check/build and PWA checks. Its optional live job was skipped because live-check repository secrets/variables were not configured. |

The local 50/100/250/500 load matrix is repeatable via `npm run test:load:matrix`. Recent one-instance results varied: warm 50 max 77 ms; 100 max 658 ms; 250 max 1,540 ms (failed); 500 max 686 ms. The first 50-client run immediately after server startup also exceeded one second. These are local measurements, not claims about Render or Vercel.

The backend commentary worker checks for generated work every second by default. The dashboard requests commentary after each new delivery and retries only while that delivery is pending, instead of continuously polling. The scorecard refreshes independently every 15 seconds, while the top-line score and ball feed update from the WebSocket. Page routes load in separate JavaScript chunks; after the first visit, the service worker can serve the saved demo snapshot immediately while refreshing it in the background. AI provider response time and quota still control when AI wording is available; the scoreboard and delivery WebSocket do not wait for it.

## Local setup

Install Java 21+, Node.js 22 and PostgreSQL 16. Docker Compose can start the local database.

```powershell
docker compose up -d
cd backend
Copy-Item .env.example .env
$env:AI_PROVIDER = "openrouter"
$env:AI_MODEL = "openrouter/free"
$env:OPENROUTER_API_KEY = "your-openrouter-api-key"
$env:ADMIN_EMAIL = "your-admin-email@example.com"
$env:ADMIN_PASSWORD = "a-private-password-at-least-12-characters"
.\mvnw.cmd spring-boot:run
```

In a second terminal

```powershell
cd frontend
npm ci
npm run dev
```

Open [Match Centre](http://localhost:5173/matches/demo). The backend is at [localhost:8080](http://localhost:8080/api/health). Flyway applies migrations at startup. The simulator generates a delivery approximately every 2.5 seconds.

Set `ADMIN_EMAIL` and a private 12–72 character `ADMIN_PASSWORD` on the backend before its first start to create or promote the operator account. New signup accounts always receive FAN. Set a random `JWT_SECRET` of at least 32 bytes in deployments; Render's Blueprint generates it. OpenRouter is the configured default: set `AI_PROVIDER=openrouter`, `AI_MODEL=openrouter/free`, and the server-only `OPENROUTER_API_KEY`. `openrouter/free` routes to a currently available free model; model availability and limits can change, and free models can be rate-limited. To enable ordered failover, set `AI_PROVIDER_PRIORITY=openrouter,groq,gemini,openai`; the primary is tried first, then configured providers in that order. OpenRouter uses `OPENROUTER_API_KEY` and `AI_OPENROUTER_MODEL`; Gemini uses `GEMINI_API_KEY` and `GEMINI_MODEL`; Groq uses `GROQ_API_KEY` and `AI_GROQ_MODEL`; OpenAI uses `OPENAI_API_KEY` and `AI_OPENAI_MODEL`. Providers with no key or model are skipped. The existing `AI_FALLBACK_PROVIDER` / `AI_FALLBACK_MODEL` settings remain supported when no priority list is configured. Create an OpenRouter key in [OpenRouter settings](https://openrouter.ai/settings/keys); do not put it in frontend variables or source control. For OpenAI, create a key at [OpenAI API keys](https://platform.openai.com/api-keys) and enable API billing; ChatGPT subscriptions and API billing are separate. Keep every key secret. Providers can return HTTP 429. On 429 or another provider failure, configured providers are tried in order; if none succeeds, Ask the Match returns verified database facts and commentary jobs persist clearly labeled score-based lines from actual delivery data. Those lines are not AI generated. If AI moderation is unavailable, a high-confidence local safety fallback blocks clear abuse while keeping ordinary chat available; it is not a substitute for AI moderation.

The Render Blueprint sets OpenRouter as primary and `openrouter,groq,gemini,openai` as the provider priority. Add `OPENROUTER_API_KEY` in Render's secret environment; set valid backup keys and model IDs only for providers you intend to use. A backup handles requests when earlier providers lack keys, are rate limited, time out or return invalid responses. At the 2.5-second simulation interval, a full day produces about 34,560 balls. Size provider quotas for batches of 10 deliveries plus Ask, moderation and innings summaries.

The ADMIN match-control page can configure both teams' batting/bowling orders, pause the always-live demo generator and record manual deliveries (batter runs, extras and wickets). Manual deliveries use the same PostgreSQL transaction, sequence assignment, score calculation and WebSocket notification as generated deliveries. Pause automatic scoring before operating a manually scored match.

### Test accounts

For local FAN testing, sign up with `test-fan@example.test` and a password you choose, then log in with the same credentials. For local ADMIN testing, set `ADMIN_EMAIL=operator@example.test` and a private `ADMIN_PASSWORD` before starting the backend. Set `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` only in your local shell when verifying a disposable fan account on the public deployment.

## Builds and tests

```powershell
cd backend
.\mvnw.cmd clean package
```

For the PostgreSQL integration suite, use a fresh disposable database, set DB_URL, DB_USERNAME and DB_PASSWORD, then set RUN_ENGINE_INTEGRATION to true before running Maven. This suite includes a 50-client WebSocket benchmark. Provider-backed testing requires a provider API key and is subject to provider quotas or charges.

```powershell
cd frontend
npm ci
npm run build
npm run test:pwa
```

`test:pwa` exercises the service worker's offline app-shell, cached-scorecard, and no-cache error paths without external services.

To check the deployed public contract, 50-client WebSocket fanout and reconnect replay, run `npm run test:live` from `frontend`. For Vercel, set `LIVE_BASE_URL=https://krickbuzz-live.vercel.app` and `LIVE_WS_URL=https://krickbuzz-api.onrender.com`; this keeps WebSocket tests on the direct backend origin. It is read-only by default. Set `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` to additionally test FAN login and server-side ADMIN denial. See [Live smoke check](docs/LIVE_SMOKE_CHECK.md) for details.

The optional `LIVE_ALLOW_WRITES=true` mode tests a prediction write/duplicate and a chat write/WebSocket broadcast. It leaves one prediction and one labelled chat message in the production database; only run it with a disposable FAN account when those records are acceptable.

The regular Maven run skips two external integration tests: `DeliveryStreamIntegrationTest` needs a fresh disposable PostgreSQL database and `RUN_ENGINE_INTEGRATION=true`; `GeminiLiveIntegrationTest` needs a Gemini key, a disposable database and `RUN_GEMINI_LIVE_TEST=true`. The live smoke script separately tests public WebSocket fanout/replay without changing match data.

GitHub Actions runs the backend suite with disposable PostgreSQL and Redis services on pull requests and pushes to `main`, then builds the frontend and runs its PWA checks. The Maven CVE scan needs the optional `NVD_API_KEY` repository secret; without it, the workflow reports a notice and skips that scan. The public live smoke job is manual and read-only by default. Configure the optional repository variable `LIVE_BASE_URL` and secrets `LIVE_TEST_EMAIL` / `LIVE_TEST_PASSWORD` for the authenticated smoke checks. Protect `main` by requiring the `Backend and frontend verification` status check and at least one review, and disallow force pushes and branch deletion.

## Deployment configuration

The container configuration builds the Java service and static frontend, with PostgreSQL storage and a same-origin HTTP and WebSocket proxy. Docker must be running.

```powershell
Copy-Item .env.production.example .env.production
# Edit .env.production with your deployment values.
docker compose --env-file .env.production -f compose.production.yml up -d --build
```

Open the configured HTTP_PORT, default 8080. Check /api/health and /api/matches/demo through the frontend. The backend is reachable through the frontend proxy. For an external host, configure a domain and TLS termination with your hosting provider. Store credentials in the provider's environment configuration. The included Compose setup has not been deployed to a public host.

On Render, `Dockerfile.render` packages the React build into Spring Boot. Serve the match page, `/api` and `/ws` on that Render origin, and use the same origin in the submission and smoke check. The Vercel project redirects browser traffic to the Render app.

Render retains existing web and Postgres compute plans when this Blueprint syncs. For the evaluation period through 31 January, check in the Render Dashboard that the web service runs continuously and the database is on a plan without the Free tier expiration. Upgrading an existing Free service or database requires a plan change in the dashboard. Configure AI keys in the service environment, then run the smoke test against the deployed origin. See [Render Free limits](https://render.com/docs/free) and [Blueprint plan settings](https://render.com/docs/blueprint-spec).

## AI usage log

| Date | Tool | Work |
|---|---|---|
| 24 Dec 2026 | OpenAI Codex | Reviewed the repository against the brief, fixed high-priority backend/frontend issues and added regression checks. |
| 25 Dec 2026 | OpenAI Codex | Added clickable player profiles, admin-managed profile fields, current-match figures and fielder attribution; updated migrations and API docs. Ran Maven, frontend build and GitHub CI. |
| Runtime AI | OpenRouter, Groq and Gemini | Server-side providers receive verified match facts for constrained Ask wording, asynchronous commentary and chat moderation. Provider calls can be rate-limited; the app then uses database-grounded answers and score-based commentary instead of presenting fallback text as generated AI. The 25 Dec live check encountered provider `429` responses. |

## Architecture

React and Vite render the dashboard. Spring Boot writes deliveries and score snapshots to PostgreSQL in a transaction. WebSocket subscribers read committed deliveries by sequence and resume from their last sequence. A separate background worker processes persisted commentary jobs through the configured AI provider. Ask the Match queries stored statistics before requesting generated text. Flyway manages schema changes.

The simulator runs one demo match in repeated two-innings cycles. The deployment is intended for one simulator instance.

## End-to-end request paths

1. **Ball and scoreboard:** the simulator or admin scorer locks the match, calculates one outcome, stores a ball with the next sequence and score snapshot, commits, then wakes WebSocket dispatchers. Browsers receive `/ws?matchId=demo&since=<last-seq>`; reconnect replay is read from PostgreSQL in sequence order.
2. **Auth and admin:** signup/login return a JWT. Signup always creates `FAN`; the operator account comes from backend-only `ADMIN_EMAIL` and `ADMIN_PASSWORD`. The backend enforces ADMIN roles for match control and manual delivery routes.
3. **Prediction:** a signed-in fan sends `{innings, over, bucket}`. The server locks the match row, rejects a closed over or duplicate, and scores from stored deliveries when the over is complete.
4. **Chat:** a signed-in fan sends `{text}`. The API applies length/empty validation, a sliding five-per-ten-second rate limit and moderation before persistence; accepted messages wake `/ws/chat` subscribers.
5. **AI:** commentary work is queued after the delivery transaction and cannot block score fanout. Ask the Match calculates facts from PostgreSQL before requesting wording. If configured providers are unavailable, it returns a concise answer from verified match facts without presenting it as AI-generated wording.

Full route, response and authorization details live in [docs/API.md](docs/API.md). The live check is documented in [docs/LIVE_SMOKE_CHECK.md](docs/LIVE_SMOKE_CHECK.md).

| Feature | Contract |
|---|---|
| Health | `GET /api/health` |
| Auth | `POST /api/auth/signup`, `POST /api/auth/login` |
| Match and replay | `GET /api/matches`, `GET /api/matches/{id}`, `GET /api/matches/{id}/balls?since={seq}`, `GET /api/matches/{id}/snapshot` |
| Live delivery | WebSocket `/ws?matchId={id}&since={seq}` |
| Predictions | `POST /api/matches/{id}/predictions`, `GET /api/matches/{id}/prediction-window`, `GET /api/matches/{id}/leaderboard` |
| Chat | `GET/POST /api/matches/{id}/chat`, WebSocket `/ws/chat?matchId={id}` |
| AI | `GET /api/matches/{id}/commentary`, `POST /api/matches/{id}/ask`, `GET /api/ai/status` |
| Admin | `POST /api/matches/{id}/simulate`, `/api/admin/matches/{id}/simulator`, `/api/admin/matches/{id}/deliveries`, roster and model-training routes (ADMIN/token protected as documented) |

## Documentation

- [API reference](docs/API.md)
- [Architecture](ARCHITECTURE.md)
- [Redis and low-latency stream setup](docs/REDIS_STREAM.md)
- [Win probability model training data](docs/MODEL_TRAINING.md)
- [20-minute walkthrough](docs/WALKTHROUGH.md)
- [Phone walkthrough notes (Hinglish)](docs/PHONE_WALKTHROUGH_HINGLISH.md)
- [Environment examples](.env.example) and [deployment example](.env.production.example)

## Live video

See [Live video setup](docs/LIVE_BROADCAST.md) for connecting an authorized
YouTube broadcast to the demo Match Centre.

