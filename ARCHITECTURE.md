# KRICKBUZZ LIVE architecture

## Components

```mermaid
flowchart LR
  Browser[React dashboard] -->|HTTP| API[Spring Boot API]
  Browser <-->|WebSocket| Hub[Delivery and chat streams]
  Simulator[Demo simulator] --> Store[(PostgreSQL)]
  API --> Store
  Hub -->|Read committed deliveries| Store
  Simulator --> Queue[Commentary jobs]
  Queue --> Worker[Background worker]
  Worker --> Gemini[Gemini API]
  Worker --> Store
  API -->|Verified match facts| Gemini
```

## Data model

Matches own ordered balls, predictions and chat messages. Users own predictions and messages. Each ball stores its sequence, delivery outcome and score snapshot. Prediction rows identify the cycle, innings and over. Commentary jobs reference balls and retain processing state.

## Replay

Each subscriber carries a sequence cursor. Subscribers at the same match and cursor share a database read and serialized messages. Each connection sends its messages independently and advances its cursor after each send. Reconnecting clients provide their last received sequence. New viewers first load the latest 60 balls, then connect from the snapshot's latest sequence to catch any intervening deliveries. Live and replay use the same database log.

Committed delivery events wake local WebSocket handlers immediately and are published to Redis Pub/Sub for other application instances. The handlers read every delivery after each client's sequence from PostgreSQL. A one-second PostgreSQL reconciliation recovers from missed Redis Pub/Sub notifications. Redis contains no ball history and has no authority over delivery order. Scorecards are cached by match and sequence for ten seconds, so a new delivery naturally gets a new cache key.

## Cricket calculations

Wides and no-balls add runs without increasing the legal-ball count. Overs use legal balls divided by six and the remainder. Run rate uses runs per six legal balls. The simulator repeats two-innings cycles with continuing sequence numbers.

## AI

Commentary jobs are processed separately from delivery generation. Ask the Match calculates supported statistics from stored balls and supplies verified values to Gemini. Generated templates are checked before inserting server-calculated values. Missing configuration or provider errors are surfaced to the caller.

## Trade-offs and current limitations

The hub groups subscribers by match and cursor for replay. Database work still grows with the number of distinct cursors. The saved local benchmark connects 50 WebSocket clients across two application instances and checks ordered delivery and reconnect replay. This is a correctness and latency smoke test, not evidence of capacity for millions of fans. Render's free Key Value currently allows 50 simultaneous Redis connections and is intended for prototypes. A production deployment needs appropriately sized compute, Redis-compatible capacity, Postgres connection planning and load tests.

Auth uses BCrypt password hashes and stateless signed HS256 JWTs. Signup always assigns FAN. ADMIN is provisioned only from private backend environment variables. Prediction writes lock the match row and rely on a database unique constraint; chat limits use a PostgreSQL advisory lock and sliding ten-second event window. Gemini moderates chat and generates commentary asynchronously. When Gemini is unavailable, chat uses a high-confidence local fallback to block explicit abuse while allowing ordinary messages; it does not claim full AI moderation coverage. Vercel proxies API paths to Render, while browser WebSockets connect to Render directly. Configure the backend hostname, admin credentials and Gemini key before treating a new deployment as fully operational.
