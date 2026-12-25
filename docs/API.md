# API reference

The backend listens on port 8080 by default. The production Compose frontend proxies `/api` and `/ws` to it. Match identifiers accept `demo` or a match UUID.

AI provider configuration: `AI_PROVIDER` selects the primary. The default is OpenRouter's `openrouter/free` router. `AI_PROVIDER_PRIORITY=openrouter,groq,gemini,openai` sets ordered failover. Configure `OPENROUTER_API_KEY` and optional `AI_OPENROUTER_MODEL` only on the backend. Each candidate needs its own server-side key and model configuration. Status endpoints expose no key material.

| Method | Path | Response |
| --- | --- | --- |
| GET | `/api/health` | `{"status":"ok"}` |
| GET | `/api/ai/status` | Configured provider/model, latest sanitized failure, provider rate-limit remaining/reset headers, and cooldown end; never key material |
| GET | `/api/ai/providers` | Sanitized provider health entries in failover order; exposes configured state and failure/quota timestamps, never keys |
| POST | `/api/auth/signup` | Public. `{email,password,name}` → `{token,user:{id,name,email,role}}`; role is always `FAN` |
| POST | `/api/auth/login` | Public. `{email,password}` → `{token,user:{id,name,email,role}}` |
| GET | `/api/matches` | Match summaries |
| GET | `/api/matches/{id}` | Match summary, or 404 |
| GET | `/api/matches/{id}/balls?since=0` | `{"balls":[...]}` with all committed deliveries after `since` through the head at request time, ascending |
| GET | `/api/matches/{id}/snapshot` | `{"balls":[...]}` with the latest 60 deliveries, newest first |
| GET | `/api/matches/{id}/prediction-window` | Current locked and upcoming over, with estimated close time |
| POST | `/api/matches/{id}/predictions` | Bearer token required. `{innings,over,bucket}` with `0-5`, `6-10`, or `11+` |
| GET | `/api/matches/{id}/leaderboard` | Ranked users, points and correct prediction counts |
| GET | `/api/matches/{id}/chat` | Latest 50 stored messages |
| POST | `/api/matches/{id}/chat` | Bearer token required. `{text}`; 422 when blocked, 429 above limit |
| GET | `/api/matches/{id}/commentary` | Latest 60 lines. `DONE` is AI-generated; `FALLBACK` is a verified-data line used while provider quota is exhausted. |
| POST | `/api/matches/{id}/ask` | Answer based on recorded statistics for the requested innings of the current cycle |
| POST | `/api/matches/{id}/simulate` | ADMIN bearer token required; advances the `demo` simulator by one saved delivery |
| GET | `/api/admin/matches/{id}/simulator` | ADMIN bearer token required; reads whether automatic demo scoring is enabled |
| PUT | `/api/admin/matches/{id}/simulator` | ADMIN bearer token required; `{ "enabled": false }` pauses automatic scoring so an operator can enter a real delivery |
| POST | `/api/admin/matches/{id}/deliveries` | ADMIN bearer token required; when auto scoring is paused, manually records `{ "runs": 4, "extras": 0, "extraType": null, "dismissalType": null, "dismissedPlayer": null }` through the same sequence, score and WebSocket pipeline |
| GET | `/api/admin/matches/{id}/roster` | ADMIN bearer token required; current batting and bowling orders for both sides |
| PUT | `/api/admin/matches/{id}/roster` | ADMIN bearer token required; replaces each side's 11-player batting order and five-player bowling order; names must be unique and bowlers must belong to their side |
| GET | `/api/matches/{id}/players/profile?name={player}` | Public player profile, verified career figures if entered, plus current-cycle batting, bowling and recorded catch figures |
| GET | `/api/admin/matches/{id}/player-profile?name={player}` | ADMIN bearer token required; reads editable profile metadata |
| PUT | `/api/admin/matches/{id}/player-profile` | ADMIN bearer token required; body `{name, photoUrl, careerMatches, careerRuns, careerWickets, careerCatches}`; photo URL must be HTTPS and career figures nonnegative |
| POST | `/api/admin/ml/training-data` | Import and retrain the win probability model from historical chase snapshots |

Ask accepts JSON `{"question":"Who is the top scorer?"}` and returns `{"answer":"..."}`. Supported topics include top scorer, runs, wickets, overs, legal balls and run rate. Questions can name the first or second innings of the current demo cycle. Questions about future play or unsupported scopes receive a refusal. Empty or oversized questions return 400. If provider wording is unavailable, the response stays clean and uses only verified PostgreSQL facts. Check `GET /api/ai/status` for the active provider's sanitized status.

Connect to `/ws?matchId=demo&since=0` for individual delivery JSON messages. Reconnect with the last received sequence to replay committed deliveries. Each delivery includes `type: "ball"`, `seq`, `sequence`, `cycle`, `innings`, `overNumber`, `ballNumber`, `legal`, `runs`, `extras`, `inningsRuns`, `inningsWickets`, `legalBalls`, `overs` and `runRate`.

Connect to `/ws/chat?matchId=demo` for recent-message snapshots when stored messages change. Committed messages push an immediate local wake-up; one-second PostgreSQL reconciliation recovers missed wake-ups. The configured AI provider is the primary moderator. When unavailable, a high-confidence local fallback blocks explicit abuse but cannot match a full language model's coverage.

## Win probability model training

The training endpoint expects multipart form field `file` and header `X-Training-Token`. Configure the same token as `ML_TRAINING_TOKEN` on the backend. Upload a CSV with `match_id,match_date,balls,runs,wickets,target,chase_won` columns. The server requires at least 10 completed matches, 40 unfinished T20 chase snapshots, and both chase outcomes. A successful upload replaces the active training set and returns the training match count and validation Brier score. See [training data format](MODEL_TRAINING.md).

Signup always creates FAN users. An operator account is created or promoted at backend startup from `ADMIN_EMAIL` and `ADMIN_PASSWORD`; those values never come from signup input. JWTs are signed with `JWT_SECRET` and expire according to `JWT_TTL`. Passwords are stored with BCrypt. The `demo` simulator endpoint and `/api/admin/**` endpoints require the ADMIN role.

Prediction submission takes a pessimistic lock on the match row before checking the next open over. The unique database index rejects duplicate user predictions for a match cycle, innings and over. Chat rate limits use a PostgreSQL advisory lock and a sliding ten-second timestamp window so the limit also holds across API instances. Chat moderation calls Gemini when configured and available, then applies a high-confidence local fallback during provider outages.

