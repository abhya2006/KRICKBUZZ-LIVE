# KRICKBUZZ LIVE

A cricket dashboard with a PostgreSQL-backed demo simulator, live delivery replay, prediction settlement and configurable Groq/Gemini/OpenAI AI.

## Current status

The dashboard includes the live engine, persisted ball replay, JWT fan accounts, over predictions, leaderboard, moderated chat, Ask the Match, and server-enforced admin controls. AI features use the configured provider. PostgreSQL and 50-client WebSocket integration tests are opt-in.

The Vercel frontend is also an installable PWA. Once a device has opened the demo match while online, it stores the app shell and latest public demo snapshot/scorecard locally. Offline navigation opens the app with the saved data; chat, predictions, and live updates need a connection.

## Local setup

Install Java 21+, Node.js 22 and PostgreSQL 16. Docker Compose can start the local database.

```powershell
docker compose up -d
cd backend
Copy-Item .env.example .env
$env:AI_PROVIDER = "groq"
$env:AI_MODEL = "openai/gpt-oss-20b"
$env:GROQ_API_KEY = "your-key"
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

Set `ADMIN_EMAIL` and a private 12–72 character `ADMIN_PASSWORD` on the backend before its first start to create or promote the operator account. New signup accounts always receive FAN. Set a random `JWT_SECRET` of at least 32 bytes in deployments; Render's Blueprint generates it. Configure one AI provider at a time. For Gemini, set `AI_PROVIDER=gemini`, `GEMINI_API_KEY`, and optionally `GEMINI_MODEL` (defaults to `gemini-3.5-flash-lite`). For Groq, set `AI_PROVIDER=groq`, `AI_MODEL=openai/gpt-oss-20b`, and `GROQ_API_KEY`. For OpenAI, create a key at [OpenAI API keys](https://platform.openai.com/api-keys), enable API billing, then set `AI_PROVIDER=openai`, `AI_MODEL=gpt-6-luna`, and `OPENAI_API_KEY` in the backend environment. ChatGPT subscriptions and API billing are separate. Check current token prices at [OpenAI API pricing](https://platform.openai.com/pricing/). Keep every key secret. Providers can return HTTP 429. On 429, the API observes the provider retry/reset window, Ask the Match returns verified database facts, and commentary jobs persist clearly labeled score-based lines from actual delivery data. Those lines are not AI generated. If AI moderation is unavailable, a high-confidence local safety fallback blocks clear abuse while keeping ordinary chat available; it is not a substitute for AI moderation.

The ADMIN match-control page can configure both teams' batting/bowling orders, pause the always-live demo generator and record manual deliveries (batter runs, extras and wickets). Manual deliveries use the same PostgreSQL transaction, sequence assignment, score calculation and WebSocket notification as generated deliveries. Pause automatic scoring before operating a manually scored match.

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

To check the deployed public contract, 50-client WebSocket fanout and reconnect replay, run `npm run test:live` from `frontend`. It is read-only by default. Set `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` to additionally test FAN login and server-side ADMIN denial. See [Live smoke check](docs/LIVE_SMOKE_CHECK.md) for details.

## Deployment configuration

The container configuration builds the Java service and static frontend, with PostgreSQL storage and a same-origin HTTP and WebSocket proxy. Docker must be running.

```powershell
Copy-Item .env.production.example .env.production
# Edit .env.production with your deployment values.
docker compose --env-file .env.production -f compose.production.yml up -d --build
```

Open the configured HTTP_PORT, default 8080. Check /api/health and /api/matches/demo through the frontend. The backend is reachable through the frontend proxy. For an external host, configure a domain and TLS termination with your hosting provider. Store credentials in the provider's environment configuration. The included Compose setup has not been deployed to a public host.

Vercel's frontend config proxies `/api` to the Render service named `krickbuzz-api` and connects WebSockets to that Render host. If the Render service was renamed, update `frontend/vercel.json` and the production WebSocket host in `frontend/src/api/deliveries.ts`.

## Architecture

React and Vite render the dashboard. Spring Boot writes deliveries and score snapshots to PostgreSQL in a transaction. WebSocket subscribers read committed deliveries by sequence and resume from their last sequence. A separate background worker processes persisted commentary jobs through the configured AI provider. Ask the Match queries stored statistics before requesting generated text. Flyway manages schema changes.

The simulator runs one demo match in repeated two-innings cycles. The deployment is intended for one simulator instance.

## Documentation

- [API reference](docs/API.md)
- [Architecture](ARCHITECTURE.md)
- [Redis and low-latency stream setup](docs/REDIS_STREAM.md)
- [Win probability model training data](docs/MODEL_TRAINING.md)
- [20-minute walkthrough](docs/WALKTHROUGH.md)
- [Environment examples](.env.example) and [deployment example](.env.production.example)

## Live video

See [Live video setup](docs/LIVE_BROADCAST.md) for connecting an authorized
YouTube broadcast to the demo Match Centre.

