# API reference

The backend listens on port 8080 by default. The production Compose frontend proxies `/api` and `/ws` to it. Match identifiers accept `demo` or a match UUID.

| Method | Path | Response |
| --- | --- | --- |
| GET | `/api/health` | `{"status":"ok"}` |
| GET | `/api/matches` | Match summaries |
| GET | `/api/matches/{id}` | Match summary, or 404 |
| GET | `/api/matches/{id}/balls?since=0` | `{"balls":[...]}` with up to 200 deliveries after `since`, ascending |
| GET | `/api/matches/{id}/snapshot` | `{"balls":[...]}` with the latest 60 deliveries, newest first |
| GET | `/api/matches/{id}/prediction-window` | Current locked and upcoming over, with estimated close time |
| GET | `/api/matches/{id}/leaderboard` | Ranked users, points and correct prediction counts |
| GET | `/api/matches/{id}/chat` | Latest 50 stored messages |
| GET | `/api/matches/{id}/commentary` | Latest 60 commentary job states and available lines |
| POST | `/api/matches/{id}/ask` | Answer based on current innings statistics |

Ask accepts JSON `{"question":"Who is the top scorer?"}` and returns `{"answer":"..."}`. Supported topics include top scorer, runs, wickets, overs and run rate. Empty or oversized questions return 400. Missing Gemini configuration returns 503 for requests needing generated text. Provider or generated-text failures return 502. Questions without available matching statistics receive a data-unavailable response.

Connect to `/ws?matchId=demo&since=0` for individual delivery JSON messages. Reconnect with the last received sequence to replay committed deliveries. Each delivery includes `type: "ball"`, `seq`, `sequence`, `cycle`, `innings`, `overNumber`, `ballNumber`, `legal`, `runs`, `extras`, `inningsRuns`, `inningsWickets`, `legalBalls`, `overs` and `runRate`.

Connect to `/ws/chat?matchId=demo` for recent-message snapshots when stored messages change.

## Unavailable contracts

Signup, login, prediction submission and chat posting endpoints are not implemented. The account pages and write controls are previews. JWT and role authorization, chat posting limits and AI moderation remain outstanding. Do not expose the application as a complete production service until these requirements are implemented and independently verified.
