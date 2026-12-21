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

## Cricket calculations

Wides and no-balls add runs without increasing the legal-ball count. Overs use legal balls divided by six and the remainder. Run rate uses runs per six legal balls. The simulator repeats two-innings cycles with continuing sequence numbers.

## AI

Commentary jobs are processed separately from delivery generation. Ask the Match calculates supported statistics from stored balls and supplies verified values to Gemini. Generated templates are checked before inserting server-calculated values. Missing configuration or provider errors are surfaced to the caller.

## Trade-offs and current limitations

The hub groups subscribers by match and cursor for polling. Database work still grows with the number of distinct cursors and application instances. A shared event bus could reduce polling across instances. The current benchmark covers 50 local clients, with no production capacity guarantee.

Account and role workflows, prediction submission, chat posting and moderation remain incomplete. The demo is not ready for public production use. Live Gemini behavior requires a configured API key.
