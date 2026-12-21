# Fast live delivery and cache

## Event path

1. Spring writes and commits every ball and score snapshot in PostgreSQL.
2. After commit, the app publishes a short match ID and sequence hint to Redis Pub/Sub.
3. Each backend instance wakes its WebSocket dispatcher when it receives the hint.
4. The dispatcher reads committed balls after each fan's cursor from PostgreSQL and sends them in sequence order.
5. If a Redis Pub/Sub hint is lost or Redis is briefly down, each instance checks its active matches against PostgreSQL once a second and catches up.

Redis Pub/Sub carries notifications only. PostgreSQL holds the durable ball history and powers reconnect replay.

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

The tool first opens all clients, measures deliveries created after the clients connect, checks sequence continuity and verifies replay from an earlier cursor. Local machine timing does not represent internet or production latency.
