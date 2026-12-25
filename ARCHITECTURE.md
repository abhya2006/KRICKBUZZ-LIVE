# KRICKBUZZ LIVE — Architecture and Reviewer Guide

This document explains the deployed product from the browser to storage, including the choices that keep score updates independent from AI availability. The diagrams describe the current implementation; they do not imply that every optional external integration is currently healthy.

## 1. System context

```mermaid
flowchart LR
  Fan[Fan / reviewer browser]
  Operator[Match operator]
  Web[Vercel React + Vite PWA]
  API[Spring Boot API on Render]
  DB[(Render PostgreSQL)]
  Redis[(Render Key Value / Redis Pub/Sub)]
  AI[Configured AI provider · OpenRouter/Groq/Gemini/OpenAI]

  Fan -->|HTTPS: score, accounts, chat, predictions, Q&A| Web
  Operator -->|HTTPS + bearer JWT| Web
  Web -->|/api proxy| API
  Web <-->|WSS: /ws and /ws/chat| API
  API -->|durable match state| DB
  API -.->|delivery wake-up hints; optional| Redis
  Redis -.->|wake other instances| API
  API -->|async commentary, summaries, moderation, answer wording| AI
```

**Trust boundaries:** the browser is untrusted. Password hashing, role checks, match state transitions, score calculations, prediction settlement and verified AI facts remain on the backend. AI-provider keys, the JWT signing secret, admin provisioning values, database credentials and Redis URL belong in backend hosting secrets only.

## 2. Runtime/deployment architecture

```mermaid
flowchart TB
  subgraph Client[Fan device]
    SPA[React SPA · responsive dashboard · theme · PWA cache]
    AuthState[JWT session state]
    SPA --> AuthState
  end
  subgraph Render[Render web service]
    Spring[Spring Boot 3 · Java 21 · REST and app shell]
    Ws[WebSocket handlers · delivery and chat]
    Sim[Always-live demo simulator]
    Jobs[Async commentary and innings-summary workers]
    Spring <--> Ws
    Sim --> Spring
    Spring --> Jobs
  end
  DB[(PostgreSQL · source of truth)]
  KV[(Redis-compatible Key Value · optional fanout/cache)]
  LLM[Configured AI provider · external dependency]
  SPA <-->|HTTPS app shell and API| Spring
  SPA <-->|Same-origin WSS| Ws
  Spring --> DB
  Sim --> DB
  Ws --> DB
  Spring -.-> KV
  KV -.-> Ws
  Jobs --> LLM
  Jobs --> DB
```

Vercel serves the React/Vite client and rewrites HTTP API requests to the Render Spring Boot service. Browsers open the delivery and chat WebSockets directly against Render. The Render service also serves the app shell for same-origin/local deployment. Render provisions PostgreSQL and the Blueprint describes a private Redis-compatible Key Value service. PostgreSQL remains authoritative if Redis is unavailable. The demo simulator is designed for one active simulator writer, with a match-row lock to serialize concurrent delivery writes.

## 3. Backend layers and responsibilities

```mermaid
flowchart TB
  HTTP[REST controllers + WebSocket handlers]
  DTO[Request/response DTOs and validation]
  SEC[Spring Security · JWT filter · FAN/ADMIN authorization]
  SVC[Application services]
  ENG[Cricket engine · score state · rotation · prediction rules]
  REPO[Spring Data repositories + JDBC job queries]
  DB[(PostgreSQL + Flyway schema)]
  AI[AI provider client + async workers]
  CACHE[Sequence-keyed scorecard cache]
  HTTP --> SEC --> DTO --> SVC
  SVC --> ENG
  SVC --> REPO --> DB
  SVC -. verified facts / queued work .-> AI
  SVC --> CACHE
  CACHE -. optional shared cache .-> DB
```

| Layer | Main code | Responsibility |
|---|---|---|
| HTTP and socket adapters | `controller/`, `stream/` | Map routes, validate inputs and expose delivery/chat streams. |
| Security | `config/SecurityConfig`, `auth/` | Stateless JWT auth, role enforcement, BCrypt password hashes and private admin bootstrap. |
| Services | `service/` | Coordinate match, delivery, prediction, chat, roster and scorecard use cases. |
| Cricket/domain logic | `engine/`, `entity/`, `prediction/` | Legal-ball accounting, innings transitions, player rotation, outcome scoring and win probability. |
| Persistence | `repository/`, Flyway migrations | Store durable facts and constraints; migrations are the schema history. |
| AI integration | `ai/` | Request constrained wording from the configured provider using server-verified match facts; process commentary asynchronously. |

The REST contract is documented in [docs/API.md](docs/API.md). Local and hosted configuration variables are described in [README.md](README.md) and `.env.example`.

## 4. Domain/data model

```mermaid
erDiagram
  MATCH ||--o{ BALL : records
  MATCH ||--o{ PREDICTION : receives
  USER ||--o{ PREDICTION : submits
  MATCH ||--o{ CHAT_MESSAGE : contains
  USER ||--o{ CHAT_MESSAGE : authors
  BALL ||--o| BALL_COMMENTARY_JOB : queues
  MATCH ||--o{ MATCH_PLAYER : configures
  MATCH ||--o{ INNINGS_SUMMARY : queues

  MATCH {
    uuid id PK
    string public_id UK
    string status
    string home_team
    string away_team
  }
  USER {
    uuid id PK
    string email UK
    string password_hash
    string role
  }
  BALL {
    uuid id PK
    uuid match_id FK
    bigint sequence_number
    int cycle_number
    int innings
    boolean legal
    int runs
    int extras
    int innings_runs
    int innings_wickets
    int legal_balls
  }
  PREDICTION {
    uuid id PK
    uuid user_id FK
    uuid match_id FK
    int cycle_number
    int innings
    int over_number
    string bucket
    int points
  }
  CHAT_MESSAGE {
    uuid id PK
    uuid user_id FK
    uuid match_id FK
    string text
    datetime created_at
  }
  BALL_COMMENTARY_JOB {
    uuid ball_id PK,FK
    string status
    int attempts
    datetime next_attempt_at
  }
  MATCH_PLAYER {
    uuid match_id PK,FK
    string side PK
    int batting_order PK
    int bowling_order
    string name
  }
  INNINGS_SUMMARY {
    uuid id PK
    uuid match_id FK
    int cycle_number
    int innings_number
    string status
    string highlight_one
    string highlight_two
    string highlight_three
  }
```

`balls` is an append-only delivery history for the demo match. Each delivery has a match-scoped increasing `sequence_number` and a score snapshot. Unique database constraints protect sequence and prediction idempotency. Prediction identity includes match cycle, innings and over, so a repeating demo cycle does not collide with an earlier cycle. Chat and AI job state persist in PostgreSQL. Player batting/bowling orders are stored in `match_players`; generated innings highlights are stored in `innings_summaries`. Flyway versions the schema (`V1`–`V10` in the current project).

## 5. Live delivery path and replay

```mermaid
sequenceDiagram
  participant Sim as Simulator or admin scorer
  participant API as DeliveryService
  participant PG as PostgreSQL
  participant Event as After-commit signal
  participant Redis as Redis Pub/Sub (optional)
  participant Hub as WebSocket handler
  participant Fan as Fan browser
  Sim->>API: produce/submit one outcome
  API->>PG: lock match row; read last ball; calculate state
  API->>PG: insert ball + snapshot + commentary job
  PG-->>API: commit
  API-->>Event: publish match and sequence hint
  Event-->>Hub: local wake-up
  Event-.->Redis: publish wake-up hint
  Redis-.->Hub: wake other instances
  Hub->>PG: read every row after client cursor, ascending
  Hub-->>Fan: JSON ball {type:"ball", seq, ...}
```

Each socket stores its own last-sent sequence cursor. On connection, `/ws?matchId=demo&since=N` reads durable rows after `N`; sending a wake-up only prompts a database read. Redis carries notification hints, never score data. A periodic PostgreSQL reconciliation (one-second interval) catches missed Redis messages and supports operation during a Redis outage. A client reconnects with the last sequence it processed, then receives subsequent events in database order. Do not use only the current snapshot as a replay source.

The initial browser load fetches a snapshot, then opens the socket from the snapshot's last sequence. Any balls committed in between are replayed. Both automatic and manual deliveries pass through the same locked service and persistence path. The admin must pause automatic simulation before recording a manual delivery.

### Cricket state rules

- `sequence_number` increments for every persisted delivery, including wides and no-balls.
- Wides and no-balls add extras but do not increment `legal_balls`; the following legal ball uses the same ball number.
- Overs are rendered as `floor(legalBalls / 6).remainder(legalBalls % 6)`, not decimal division.
- Run rate is `runs × 6 / legalBalls`, rounded for display; it is zero before a legal ball.
- Innings transition after 120 legal balls, 10 wickets, or a successful chase. The demo loops through two innings and increments cycle while delivery sequence remains increasing.

## 6. Auth and authorization

```mermaid
sequenceDiagram
  participant Browser
  participant Auth as AuthController/AuthService
  participant PG as PostgreSQL
  participant Filter as JWT filter + SecurityConfig
  Browser->>Auth: POST signup {email,password,name}
  Auth->>PG: BCrypt hash and save with role FAN
  Auth-->>Browser: {token,user}
  Browser->>Filter: protected request + Bearer token
  Filter->>Filter: validate signature, expiry and role claim
  Filter->>Auth: establish AuthPrincipal
  Auth-->>Browser: allowed result or 401/403
```

Signup does not accept a role and always creates `FAN`. The operator account is provisioned from backend-only `ADMIN_EMAIL`, `ADMIN_PASSWORD` and optional `ADMIN_NAME` at startup; it is not created through public signup. Admin APIs and `/api/matches/{id}/simulate` require `ROLE_ADMIN` on the server. The UI hiding a button is not considered authorization. Passwords use BCrypt; JWTs are signed and stateless. Keep the bootstrap password and signing secret out of Vercel and source control.

## 7. Predictions and leaderboard

Prediction writes lock the match row before determining the active/upcoming over. A fan submits one bucket (`0-5`, `6-10`, `11+`) per match cycle, innings and over. Once that over begins, writes are rejected as locked. After the over is complete, stored deliveries determine actual total runs and the server awards 10 points for the exact bucket, 3 for an adjacent bucket and 0 otherwise. An over skipped by an innings ending early is settled as `VOID` and excluded from leaderboard totals. A database uniqueness constraint is the final duplicate guard.

## 8. Chat flow and moderation

```mermaid
sequenceDiagram
  participant Fan
  participant API as ChatController/ChatWriteService
  participant PG as PostgreSQL
  participant AI as configured AI moderator
  participant WS as /ws/chat subscribers
  Fan->>API: POST chat {text} + JWT
  API->>PG: advisory lock + check 5 messages/10 sec
  API->>AI: moderate message (when configured)
  alt abuse detected
    AI-->>API: BLOCK
    API-->>Fan: HTTP 422
  else accepted or provider unavailable
    API->>PG: persist message
    API-->>Fan: message receipt
    API-->>WS: publish commit wake-up
    WS->>PG: read recent messages
    WS-->>Fan: updated chat snapshot
  end
```

The rate check uses PostgreSQL advisory locking and a sliding time window, so concurrent requests do not evade the five-per-ten-second cap. The configured AI provider is the primary moderator. When the provider is unavailable, a high-confidence local fallback blocks clear abuse while allowing ordinary messages; that fallback has narrower language coverage than an available AI moderator. Chat writes require a signed-in fan account. `/ws/chat?matchId=demo` sends the latest stored chat snapshot on connect and after committed writes. A browser must log in before it can post; anonymous POST requests receive `401`.

## 9. AI commentary, Ask the Match and summaries

**Commentary:** delivery commit and WebSocket publish do not wait for the AI provider. The same transaction queues a commentary job; a background worker claims bounded batches from PostgreSQL, sends only per-ball facts to the configured provider, validates returned style fields, and builds each line using server-held ball data. Job status, attempt count, lease and retry time persist. Provider `429`/timeouts can delay or exhaust jobs, so the dashboard can show pending/failed commentary while the scoreboard continues.

**Ask the Match:** the backend recognizes supported statistics and scopes the lookup to the indicated innings of the current cycle. With no innings specified it uses the latest delivery. The provider receives verified facts for phrasing. Future questions and unsupported scopes receive a refusal. Provider errors return a labelled database-fact answer when a requested statistic is available.

**Innings summaries:** completion queues a persisted summary job with match/innings facts; a worker requests three highlights. This integration is also subject to provider quota and availability.

## 10. Frontend architecture and accessibility

React pages cover home, match centre, match detail, auth and protected admin panel. Hooks keep match fetch, sequence-aware WebSocket delivery and API health separate from presentation. The UI includes loading, error and empty states, keyboard-operable controls, labelled inputs, status text and responsive layouts. Dark/light theme preference is handled in the browser. The PWA has a web manifest, an install affordance, a service worker and an app-shell cache. The worker network-first caches public demo snapshot/scorecard/ball/commentary GET responses; when offline, the saved score can be shown, while chat, predictions and new live updates require a network. Cache contents are public demo data, never auth tokens or private API responses.

## 11. Failure behavior and operational truth

| Failure | Current behavior | What remains unavailable |
|---|---|---|
| AI-provider quota/rate limit (`429`) | Delivery writes and scoreboard continue. A configured backup handles AI requests during primary quota cooldown. When quota is exhausted across configured providers, commentary uses score-based lines and chat uses its explicit-abuse filter. | AI wording and summaries depend on an available provider. |
| Redis disconnect | PostgreSQL remains the durable source; periodic reconciliation replays deliveries to connected clients. | Cross-instance immediate wake-ups and shared Redis cache are degraded; fallback may add up to the reconciliation interval. |
| Browser disconnect | Client reconnects with its last processed `seq` and the server replays later persisted rows. | No updates while offline; PWA only displays saved score data. |
| PostgreSQL unavailable | Health may fail and durable delivery/prediction/chat operations cannot safely continue. | Writes and authoritative replay; Redis is not a substitute for PostgreSQL. |
| Render free instance cold start | First request may wait while the instance wakes. | Sub-second first response cannot be guaranteed while cold. |

Production has previously reported AI-provider `429` and Redis connection errors. PostgreSQL remains the score source of truth and periodic reconciliation is the Redis fallback. A `200` health response alone does not prove AI quota or Redis cross-instance fanout is healthy. The current AI-provider status is exposed through `GET /api/ai/status`; see [Redis stream setup](docs/REDIS_STREAM.md) and [API reference](docs/API.md).

## 12. Scaling path and known limits

For multiple API instances, keep PostgreSQL as the durable log, use Redis Pub/Sub only for cross-instance wake-ups, and retain replay/reconciliation. A production smoke run opened 50 simultaneous WebSocket clients and measured a **665 ms first-client-to-p95 fanout spread** for one delivery. This is a point-in-time sample and does not measure commit-to-first-client time, sustained throughput, or 100,000-fan capacity. At much higher fan counts, likely pressure points are WebSocket connection memory/file descriptors, per-client socket writes, PostgreSQL read/connection load for many distinct cursors, and single-instance simulator/worker throughput. Scale with measured capacity: multiple stateless API instances, adequately sized Redis, PostgreSQL pool/read planning, bounded broadcast batches and queue workers, and production-like load tests.

## 13. Reviewer walkthrough map

1. Start with the system/deployment diagrams and identify browser, API, PostgreSQL, Redis and configured AI-provider trust boundaries.
2. Follow a ball from `DeliveryService` to a PostgreSQL commit, after-commit wake-up and `DeliverySocketHandler` replay.
3. Explain reconnect correctness using the client cursor and database-backed `sequence_number`.
4. Explain role enforcement with `AuthService`, `AdminBootstrap` and `SecurityConfig`; public signup always creates FAN.
5. Explain prediction locking/unique constraint and scoring from stored deliveries.
6. Explain that AI receives verified facts and runs outside the critical scoreboard path; mention provider quota as an external dependency.
7. Review the failure table and avoid presenting local load-test numbers as production SLOs.

See [docs/WALKTHROUGH.md](docs/WALKTHROUGH.md) for a timed presentation outline.

## 14. Live verification snapshot and repeatable checks

The public implementation was checked on **23 December 2026**. Results below are point-in-time evidence, not an availability promise:

| Flow | Observed result |
|---|---|
| HTTP | `/api/health`, `/api/matches`, `/api/matches/demo/scorecard`, `/balls`, `/commentary`, `/leaderboard`, `/chat`, `/prediction-window`, `/ask` and `/api/ai/status` responded during smoke runs. Ask returned a PostgreSQL-derived fact but labelled AI wording unavailable. |
| Live delivery | One 50-client run delivered the same increasing sequence to every client; first-client-to-p95 spread was 665 ms. |
| Reconnect | After a 5.6-second disconnected interval, the socket replayed two missed ball sequences in increasing order. |
| Chat read | GET returned stored messages and `/ws/chat` returned its initial snapshot. Anonymous POST correctly returned `401`. A signed-in message write and its broadcast were not exercised in the read-only check. |
| Auth | Auth service/JWT behavior has unit coverage. The latest production smoke run skipped FAN login because no disposable test account credentials were supplied, so production FAN-versus-ADMIN behavior was not confirmed there. |
| Predictions | Window and leaderboard GETs responded. Authenticated create, duplicate, lock and settlement were not run against production. |
| AI | Provider status reported Groq configured but rate-limited. The service returned its verified-facts Ask fallback; this is not AI-generated wording. |
| PWA | Service-worker offline logic has three passing automated tests. The current production review did not perform a browser-level offline session. |

Run the public live checks from `frontend`:

```powershell
npm run test:live
```

The default is read-only and opens 50 WebSocket connections, waits for a fresh sequence, tests API replay and reconnect replay, and reports an AI-provider warning if status is rate-limited. To test FAN login and ADMIN denial, set `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` to a disposable fan account. To additionally test one prediction, duplicate rejection, one chat write and its WebSocket broadcast, set `LIVE_ALLOW_WRITES=true`; this permanently adds one prediction and one labelled chat message to the live database. See [docs/LIVE_SMOKE_CHECK.md](docs/LIVE_SMOKE_CHECK.md) before enabling writes.

Local automated verification on the same project snapshot: Maven ran 41 tests with 0 failures and 0 errors; two opt-in PostgreSQL/provider integration tests were skipped. PWA tests ran 3/3 successfully and the frontend production build passed. The opt-in integration suite needs a fresh disposable PostgreSQL database and must not be run against production.
