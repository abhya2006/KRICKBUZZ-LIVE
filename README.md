# KRICKBUZZ LIVE

A cricket dashboard with a PostgreSQL-backed demo simulator, live delivery replay, prediction settlement and Gemini commentary.

## Current status

The live engine, scoreboard, read-only prediction and chat panels, leaderboard reads, and Ask the Match are implemented. Account registration and login, prediction submissions and chat posting remain unavailable. The application is incomplete for public production use. Gemini generation requires an API key.

## Local setup

Install Java 21+, Node.js 22 and PostgreSQL 16. Docker Compose can start the local database.

```powershell
docker compose up -d
cd backend
Copy-Item .env.example .env
$env:GEMINI_API_KEY = "your-key"
.\mvnw.cmd spring-boot:run
```

In a second terminal

```powershell
cd frontend
npm ci
npm run dev
```

Open [Match Centre](http://localhost:5173/matches/demo). The backend is at [localhost:8080](http://localhost:8080/api/health). Flyway applies migrations at startup. The simulator generates a delivery approximately every 2.5 seconds.

## Builds and tests

```powershell
cd backend
.\mvnw.cmd clean package
```

For the PostgreSQL integration suite, use a fresh disposable database, set DB_URL, DB_USERNAME and DB_PASSWORD, then set RUN_ENGINE_INTEGRATION to true before running Maven. This suite includes a 50-client WebSocket benchmark. The real Gemini test additionally requires GEMINI_API_KEY and RUN_GEMINI_LIVE_TEST=true. Provider calls may incur charges.

```powershell
cd frontend
npm ci
npm run build
```

## Deployment configuration

The container configuration builds the Java service and static frontend, with PostgreSQL storage and a same-origin HTTP and WebSocket proxy. Docker must be running.

```powershell
Copy-Item .env.production.example .env.production
# Edit .env.production with your deployment values.
docker compose --env-file .env.production -f compose.production.yml up -d --build
```

Open the configured HTTP_PORT, default 8080. Check /api/health and /api/matches/demo through the frontend. The backend is reachable through the frontend proxy. For an external host, configure a domain and TLS termination with your hosting provider. Store credentials in the provider's environment configuration. The included Compose setup has not been deployed to a public host.

## Architecture

React and Vite render the dashboard. Spring Boot writes deliveries and score snapshots to PostgreSQL in a transaction. WebSocket subscribers read committed deliveries by sequence and resume from their last sequence. A separate background worker processes persisted commentary jobs through Gemini. Ask the Match queries stored statistics before requesting generated text. Flyway manages schema changes.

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
