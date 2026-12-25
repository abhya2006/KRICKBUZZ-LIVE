# KRICKBUZZ LIVE — Architecture and Reviewer Guide

This document is the High-Level Design (HLD) and Low-Level Design (LLD) for KRICKBUZZ LIVE. It covers system boundaries, deployment, backend components, data ownership, sequence flows, failure recovery, security, and scaling limits. Diagrams describe the implementation; optional integrations and provider health are called out separately instead of being presented as guaranteed.

## 1. HLD — system context and responsibilities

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
  API -.->|optional delivery wake-up hints| Redis
  Redis -.->|wake other instances| API
  API -->|async commentary, summaries, moderation, answer wording| AI
```

**Trust boundaries:** the browser is untrusted. Password hashing, role checks, match state transitions, score calculations, prediction settlement and verified AI facts remain on the backend. AI-provider keys, the JWT signing secret, admin provisioning values, database credentials and Redis URL belong in backend hosting secrets only.

## 2. Runtime/deployment architecture

```mermaid
flowchart TB
  subgraph Client[Fan or operator device]
    SPA[React SPA · responsive dashboard · theme · PWA cache]
    AuthState[JWT session state]
    SPA --> AuthState
  end
  subgraph Vercel[Vercel edge deployment]
    Static[Static React/Vite assets]
    Rewrite[HTTPS /api rewrite]
    Static --> SPA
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
  SPA -->|HTTPS API request| Rewrite
  Rewrite --> Spring
  SPA <-->|Direct WSS /ws and /ws/chat| Ws
  Spring --> DB
  Sim --> DB
  Ws --> DB
  Spring -.-> KV
  KV -.-> Ws
  Jobs --> LLM
  Jobs --> DB
```

Vercel serves the React/Vite client and rewrites HTTP API requests to the Render Spring Boot service. Browsers open delivery and chat WebSockets directly against Render; WebSocket upgrades do not use the Vercel HTTP rewrite. The Render service also serves the app shell for same-origin/local deployment. Render provisions PostgreSQL and the Blueprint describes a private Redis-compatible Key Value service. PostgreSQL remains authoritative if Redis is unavailable. A match-row lock serializes delivery writers; deployment must still keep only one automatic simulator leader to avoid intentionally generating multiple deliveries per tick.

### HLD — container contract

| Container | Runs where | Owns | Does not own |
|---|---|---|---|
| React/Vite PWA | Vercel static hosting | Responsive views, user actions, local theme, public offline score snapshot | Authorization decisions, score math, secrets, durable match state |
| Spring Boot API | Render Docker web service | JWT checks, business rules, cricket state transitions, REST and WebSocket sessions, async work | Long-term durable records outside PostgreSQL |
| PostgreSQL | Render managed database | Users, matches, sequence log, score snapshots, predictions, chat, roster/profile data and job state | Low-latency cross-instance wake-up delivery |
| Redis-compatible service | Render private Key Value, optional | Pub/Sub wake-up hints and rebuildable cache entries | Authoritative event history or score correctness |
| AI providers | External OpenRouter/Groq/Gemini/OpenAI endpoints | Optional constrained wording, commentary style and moderation classification | Match facts, final statistical calculations or permissions |

### HLD — request and event topology

```mermaid
flowchart LR
  Browser[Browser / PWA]
  Vercel[Vercel static assets + HTTP rewrite]
  API[Spring REST controllers]
  WS[Spring WebSocket hub]
  Services[Auth / delivery / prediction / chat / AI services]
  PG[(PostgreSQL source of truth)]
  Redis[(Redis Pub/Sub + cache)]
  Provider[AI provider chain]
  Browser -->|GET/POST /api/*| Vercel --> API
  Browser <-->|WSS /ws, /ws/chat| WS
  API --> Services
  Services <-->|transactions and ordered reads| PG
  Services -. event hints .-> Redis
  Redis -. other-instance wake-up .-> WS
  Services -. facts or constrained prompts .-> Provider
```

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

### LLD — component call graph

```mermaid
flowchart TB
  subgraph Adapters[HTTP and socket adapters]
    AuthC[AuthController]
    MatchC[Match / scorecard / prediction controllers]
    ChatC[ChatController]
    AdminC[Admin controllers]
    DeliveryWS[DeliverySocketHandler]
    ChatWS[ChatSocketHandler]
  end
  Security[SecurityConfig + JWT filter]
  AuthS[AuthService + AdminBootstrap]
  DeliveryS[DeliveryService]
  PredictionS[PredictionService]
  ChatS[ChatWriteService + moderation + rate limiter]
  Facts[MatchFactsService + AskService]
  Jobs[CommentaryWorker + InningsSummaryWorker]
  Repos[Spring Data repositories + JdbcTemplate]
  PG[(PostgreSQL)]
  AI[GeminiClient provider chain]
  Redis[Redis notifier/cache]
  Adapters --> Security
  Security --> AuthS
  Security --> DeliveryS
  Security --> PredictionS
  Security --> ChatS
  Security --> Facts
  DeliveryS --> Repos
  PredictionS --> Repos
  ChatS --> Repos
  Facts --> Repos
  Repos --> PG
  DeliveryWS --> PG
  ChatWS --> PG
  Jobs --> Repos
  Jobs --> AI
  ChatS --> AI
  DeliveryS -. wake-up .-> Redis
  Redis -. wake-up .-> DeliveryWS
```

Controllers validate and map DTOs; service methods own transaction boundaries and domain decisions. The WebSocket layer sends committed state and can reread PostgreSQL when a wake-up is missing. The AI client is an adapter, not a repository: the database supplies facts before any provider request.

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
    string photo_url
    int career_matches
    int career_runs
    int career_wickets
    int career_catches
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

`balls` is an append-only delivery history for the demo match. Each delivery has a match-scoped increasing `sequence_number` and score snapshot. It also records batter, non-striker, bowler, dismissal and an optional fielder for manually entered caught dismissals. Unique database constraints protect sequence and prediction idempotency. Prediction identity includes match cycle, innings and over, so a repeating demo cycle does not collide with an earlier cycle. Chat and AI job state persist in PostgreSQL. Player batting/bowling orders and admin-entered profile fields are stored in `match_players`; generated innings highlights are stored in `innings_summaries`. Flyway versions the schema (`V1`–`V15` in the current project).

### LLD — important constraints and indexes

| Invariant/query | Database protection |
|---|---|
| One event sequence per match | `uq_balls_match_sequence (match_id, sequence_number)` |
| One prediction per fan, cycle, innings and over | `uq_prediction_user_over` unique index |
| One summary job per innings | `uq_innings_summary (match_id, cycle_number, innings_number)` |
| Chat history by match and time | `idx_chat_messages_match_created` |
| Commentary work claiming | `idx_commentary_jobs_pending (status, next_attempt_at)` |
| Stored catch attribution lookup | Partial `idx_balls_match_cycle_fielder` where `fielder_name IS NOT NULL` |

The migration files, rather than this table, are the executable source of the schema. Flyway applies them before Hibernate validates the mapped schema.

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
  API->>PG: lock match row, read last ball, calculate state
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

### LLD — reconnect race and duplicate protection

```mermaid
sequenceDiagram
  participant UI as Browser
  participant Hub as DeliverySocketHandler
  participant PG as PostgreSQL
  participant Signal as Local/Redis wake-up
  UI->>Hub: connect /ws?matchId=demo&since=H
  Hub->>Hub: register subscriber at cursor H
  Hub->>PG: query committed balls where seq > H, ascending
  Note over Hub,PG: A new ball H+1 may commit during this replay
  PG-->>Hub: H+1...K (bounded ordered page)
  Hub-->>UI: send H+1...K serially and advance cursor after each send
  Signal->>Hub: wake-up at head K+1
  Hub->>PG: reread after subscriber cursor
  Hub-->>UI: send only rows after K
  Note over UI,PG: Duplicate/overlap notifications cause a cursor reread, not duplicate sequence output
```

One subscriber has one cursor and one in-flight send flag. Contiguous events can use the committed DTO directly; a gap, reconnect, or periodic reconciliation reads PostgreSQL. After a send, the handler compares the cursor with the highest signaled head and catches up again if a newer event arrived while the subscriber was busy. The database uniqueness constraint prevents two persisted balls from sharing a match sequence. This preserves order and replay; it does not promise delivery while a client is disconnected.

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

```mermaid
sequenceDiagram
  participant Fan
  participant API as PredictionController
  participant Service as PredictionService
  participant PG as PostgreSQL
  participant Ball as Delivery transaction
  Fan->>API: POST {innings, over, bucket} + JWT
  API->>Service: submit(match, user, target, bucket)
  Service->>PG: lock match row
  Service->>PG: read latest ball / calculate next open over
  alt target over already started or closed
    Service-->>Fan: 409 conflict
  else target is open
    Service->>PG: insert prediction (unique user/match/cycle/innings/over)
    PG-->>Fan: receipt with lock time
  end
  Ball->>PG: commit final delivery of over
  Ball->>Service: settle pending predictions in same transaction
  Service->>PG: sum stored ball runs and write points/status
  Fan->>API: GET leaderboard
  API->>PG: aggregate awarded points and correct counts
```

The match lock coordinates prediction writes with simulator/manual delivery transitions. The unique index remains the final defense against concurrent duplicate requests. Leaderboard totals are computed from settled persisted predictions, not browser state.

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

### LLD — Ask the Match grounding boundary

```mermaid
sequenceDiagram
  participant Fan
  participant Ask as AskController/AskService
  participant Facts as MatchFactsService
  participant PG as PostgreSQL
  participant Chain as GeminiClient provider chain
  Fan->>Ask: POST {question}
  Ask->>Facts: classify scope and requested cricket facts
  Facts->>PG: aggregate runs, wickets, overs, run rate and player figures
  PG-->>Facts: verified facts plus cycle/innings context
  Facts-->>Ask: fact values, or explicit no-data state
  alt supported facts available and provider available
    Ask->>Chain: question + verified facts only
    Chain-->>Ask: constrained answer template
    Ask->>Ask: validate placeholders against fact keys
  else provider unavailable or unsupported question
    Ask->>Ask: render verified-stat fallback or safe no-data refusal
  end
  Ask-->>Fan: {answer}
```

The model does not query PostgreSQL and is not trusted to calculate statistics. Facts are aggregated server-side first; returned wording is constrained and checked. The database fallback is visibly different from AI wording in the commentary status. At the 25 Dec live check, providers were rate-limited, so the data answer path worked but generated wording was not confirmed.

### LLD — asynchronous commentary worker

```mermaid
sequenceDiagram
  participant Delivery as DeliveryService
  participant PG as PostgreSQL
  participant Worker as CommentaryWorker
  participant AI as GeminiClient provider chain
  participant Read as Commentary API/UI
  Delivery->>PG: commit ball and queued commentary job
  Delivery-->>Read: ball WebSocket publish proceeds independently
  Worker->>PG: claim a bounded batch of pending jobs
  Worker->>AI: send verified per-ball facts and allowed style labels
  alt provider returns valid labels
    AI-->>Worker: structured style labels
    Worker->>PG: render server-owned names and numbers then mark DONE
  else all providers unavailable / invalid / timeout
    Worker->>PG: persist verified-data fallback or retry status
  end
  Read->>PG: fetch lines and status by ball sequence
```

The scoreboard's transaction and socket fanout never wait on this worker. The current worker batches ten balls per provider request, uses a single bounded executor and persists job status. Quota limits can still mean the line is a score-based fallback rather than LLM output.

### HLD/LLD — win probability path and training boundary

```mermaid
flowchart LR
  Admin[ADMIN with training token]
  CSV[Historical match CSV]
  Validate[Validate columns, classes and match groups]
  Split[Chronological match-level train/validation split]
  Train[Train logistic chase model]
  PG[(ml_training_samples)]
  Live[Current score, wickets, legal balls and target]
  Estimate[WinProbabilityService]
  Output[Probability + method + sample count + Brier + sequence]
  Admin -->|multipart upload| CSV --> Validate --> Split --> Train --> PG
  Live --> Estimate
  PG --> Estimate --> Output
```

The service returns `insufficient_data` when there are not enough completed decisive demo cycles or uploaded historical matches. A prediction must include its method, training count, validation Brier score and delivery sequence. Demo-simulator history is not representative of real teams; it is not presented as an accurate real-match model. No accuracy is claimed without a sufficiently sized independent chronological test set.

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

For multiple API instances, keep PostgreSQL as the durable log, use Redis Pub/Sub only for cross-instance wake-ups, and retain replay/reconciliation. The 25 Dec production smoke run opened 50 simultaneous WebSocket clients over four deliveries: maximum server-adjusted delivery lag was **275 ms**, and first-to-last client spread was **119 ms**. Reconnect replay delivered two missed events in order. These are point-in-time results; they do not measure sustained throughput, multi-instance Redis behavior, 100/250/500 production clients, or 100,000-fan capacity. Local 50/100/250/500 runs varied and one 250-client run exceeded one second. At higher fan counts, likely pressure points are WebSocket memory/file descriptors, per-client socket writes, PostgreSQL reads/connection pool, and single-instance simulator/worker throughput. Scale only after production-like tests: multiple stateless API instances, sized Redis, reviewed PostgreSQL indexes/pool, bounded dispatch and queues, and simulator leader control.

### HLD — scaling and single-writer topology

```mermaid
flowchart TB
  subgraph Instances[API instances — target topology, not a measured production claim]
    A1[API + WS instance A]
    A2[API + WS instance B]
  end
  Leader[Single active simulator leader]
  PG[(PostgreSQL event log and match lock)]
  Redis[(Redis Pub/Sub hints)]
  Fans[Fan sockets connected to either instance]
  Leader -->|serialized delivery transaction| PG
  PG -->|durable replay/reconciliation| A1
  PG -->|durable replay/reconciliation| A2
  A1 <--> Redis
  A2 <--> Redis
  A1 --> Fans
  A2 --> Fans
```

Redis is an acceleration layer, not the ownership mechanism for delivery order. PostgreSQL transactions and `uq_balls_match_sequence` protect the log. A true multi-instance deployment also needs a single active simulator leader; match-row serialization prevents conflicting writes but by itself does not ensure only one simulator schedules a write each tick. Two-instance fanout has design support and local tooling, but the public 50-client result above is not proof of two-instance operation.

### Operational signals

`GET /api/health` reports the basic API contract, not every dependency's readiness. `GET /api/ai/status` and `/api/ai/providers` expose sanitized provider health and cooldowns. Micrometer registers active delivery WebSocket connections, sent delivery counts and delivery lag; the project contains repeatable live and load scripts. Health `200` does not prove Redis, provider quota, or multi-instance fanout is healthy.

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

The public implementation was checked on **25 December 2026**. Results below are point-in-time evidence, not an availability promise:

| Flow | Observed result |
|---|---|
| HTTP and live feed | Vercel shell, API health, match scorecard, player profile and database replay returned `200`; replay was ascending. |
| 50-client WebSocket | Four consecutive deliveries reached 50 clients; max server-adjusted lag `275 ms`, max first-to-last spread `119 ms`. |
| Reconnect | Two missed deliveries replayed in order and the socket resumed at the following sequence. |
| Auth protection | Anonymous ADMIN request returned `401`. FAN login/403 was skipped because no disposable production test account was supplied. |
| Predictions/chat | Prediction window, leaderboard and chat reads returned `200`. Production writes/moderation were skipped to avoid creating test records without a disposable account. CI integration covers database, moderation, rate limit and socket paths. |
| AI | Top-scorer response came from recorded stats. Unsupported future question got a safe no-data response; the smoke script's exact-string check reported a wording mismatch. OpenRouter, Groq and Gemini were rate-limited during the check, so live LLM wording was not verified. |
| CI/PWA | GitHub run `51773483641` passed Postgres/Redis integration, backend tests, frontend checks/build, dependency checks and PWA tests. Its optional live job was skipped because its repository variables/secrets were not configured. |

Run the public live checks from `frontend`:

```powershell
npm run test:live
```

The default is read-only and opens 50 WebSocket connections, waits for a fresh sequence, tests API replay and reconnect replay, and reports an AI-provider warning if status is rate-limited. To test FAN login and ADMIN denial, set `LIVE_TEST_EMAIL` and `LIVE_TEST_PASSWORD` to a disposable fan account. To additionally test one prediction, duplicate rejection, one chat write and its WebSocket broadcast, set `LIVE_ALLOW_WRITES=true`; this permanently adds one prediction and one labelled chat message to the live database. See [docs/LIVE_SMOKE_CHECK.md](docs/LIVE_SMOKE_CHECK.md) before enabling writes.

Local `npm run test:live` is read-only by default. It opens 50 WebSockets, checks four new sequences, replays gaps and probes public APIs. Authenticated login requires a disposable FAN account. `LIVE_ALLOW_WRITES=true` additionally writes one prediction and one labelled chat message to production; do not enable it unless those records are acceptable. CI's Postgres/Redis integration uses disposable service containers. No live API keys or auth tokens are required by the read-only check.
