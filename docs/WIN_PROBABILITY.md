# Win probability

Created by Abhay Kumar Pathak

The Match Centre requests `GET /api/matches/{id}/win-probability` every 10 seconds.
The backend fits a regularized logistic regression to stored T20 chase snapshots from
up to 250 completed decisive demo cycles. It samples one snapshot per 12 legal balls.
Features include required runs per remaining ball, wickets lost, balls used, target
and a wickets/time interaction. The last 20% of cycles form a chronological validation
set for the displayed Brier score. Lower Brier scores are better.

The model is refitted on demand at most once per minute per match. First-innings
targets use a run projection blended with a 30-ball historical prior. Predictions
are estimates based on the simulator, and their calibration may differ from real
cricket. Tied cycles are excluded from training. Completed matches show the result.
At least 10 decisive completed chases are required for an estimate.

The response includes status, homeTeam, awayTeam, homeProbability, awayProbability,
method, trainingCycles, validationBrier, projectedTarget and sequence. Probabilities
are percentages. Unavailable estimates have null probabilities.

For project issues, use the [repository issue tracker](https://github.com/abhya2006/KRICKBUZZ-LIVE/issues).
