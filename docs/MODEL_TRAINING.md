# Win probability training data

The prediction model is a small logistic regression trained by the backend. It uses chase snapshots and the final result of each match. It does not need a Gemini key.

Download `model-training-template.csv` from the prediction panel and add one row for each unfinished second-innings snapshot. Include at least 10 different completed T20 matches, 40 snapshots total, and both wins and losses by the chasing team. Each match ID must use the same date and final chase result on every row.

| Column | Meaning |
| --- | --- |
| `match_id` | Stable ID for grouping snapshots from one match |
| `match_date` | Match date in `YYYY-MM-DD` format |
| `balls` | Legal balls completed in the chase, 0–119 |
| `runs` | Chasing team's runs at this snapshot, still below target |
| `wickets` | Chasing team's wickets lost, 0–9 |
| `target` | Runs required to win |
| `chase_won` | Final result for the chasing side: `true` or `false` |

Example:

```csv
match_id,match_date,balls,runs,wickets,target,chase_won
match-001,2025-04-01,30,48,1,162,true
match-001,2025-04-01,60,91,3,162,true
match-002,2025-04-02,30,35,3,150,false
match-002,2025-04-02,60,70,6,150,false
```

These four rows only illustrate the format; they do not meet the minimum upload size. The UI's training form uses `POST /api/admin/ml/training-data` with multipart field `file` and the `X-Training-Token` header. Configure `ML_TRAINING_TOKEN` on the backend, then enter the same value in the form. Upload replaces the active training set. The server splits validation by match (not by snapshot), reports a Brier score, and retrains estimates from the uploaded data. Keep the token private.
