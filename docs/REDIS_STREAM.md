# Fast live delivery and cache

## Event path

1. Spring writes and commits every ball and score snapshot in PostgreSQL.
2. After commit, the app publishes the committed delivery DTO and sequence to local listeners and Redis Pub/Sub.
3. Each backend instance sends the DTO directly when a fan's cursor is exactly one sequence behind.
4. If a client is behind or a notification is missed, the dispatcher reads the ordered committed deliveries after that fan's cursor from PostgreSQL.
5. If a Redis Pub/Sub hint is lost or Redis is briefly down, each instance checks its active matches against PostgreSQL once a second and catches up.

Redis Pub/Sub carries low-latency delivery payloads. PostgreSQL remains the source of truth and powers reconnect replay and gap repair.

The full scorecard is cached under a match and delivery sequence for ten seconds. Once a new ball arrives, its sequence gives the next scorecard a new cache key. A short local cache absorbs requests between ball updates and reduces Redis and PostgreSQL work.

## Render setup

The Blueprint adds a Redis-compatible Render Key Value service in Oregon, the same region as the web service. It wires the private connection into `REDIS_URL` and enables Pub/Sub and the shared scorecard cache with `REDIS_ENABLED=true`. Sync the Blueprint or deploy the `render.yaml` update with the web service.

Render Free Key Value has 25 MB RAM and a 50-connection limit. It is volatile and can restart, so it is suitable here only because Redis data is a rebuildable cache and wake-up channel. PostgreSQL remains the source of truth. The backend's local delivery path and one-second PostgreSQL reconciliation continue to work when Redis is unavailable.

For an independently managed deployment, set:

```properties
REDIS_ENABLED=true
REDIS_URL=redis://your-private-redis-host:6379
SIMULATOR_ENABLED=true
```

Use a private Redis-compatible endpoint and credentials required by your provider. The included production Docker Compose file starts a local Redis service. Local development defaults to Redis disabled.

## Local multi-instance check

PowerShell with Node.js, Java 21+ and a PostgreSQL database:

```powershell
$env:REDIS_ENABLED = "true"
$env:REDIS_URL = "redis://localhost:6379"
$env:STREAM_BASES = "http://localhost:18082,http://localhost:18083"
$env:CLIENTS = "50"
node scripts/measure-stream.mjs
```

The tool first opens all clients, measures deliveries created after the clients connect, corrects client/server clock skew using `X-Server-Time-Millis`, checks sequence continuity, reports first/last arrival and p50/p95/p99/max event ages, and verifies replay from an earlier cursor. It fails if any measured client is over one second. Local machine timing does not represent internet or production latency.

For the full repeatable 50/100/250/500-client matrix:

```powershell
cd frontend
$env:STREAM_BASES = "http://localhost:8080"
npm run test:load:matrix
```

To exercise two local instances sharing the same PostgreSQL and Redis services, list both origins in `STREAM_BASES`. The matrix stops with a nonzero exit if any measured client is over 1 second. Record each run's JSON output with the environment and commit; do not extrapolate the 50-client result to larger counts.
