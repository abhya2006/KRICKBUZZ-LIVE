CREATE TABLE ml_training_samples (
    id BIGSERIAL PRIMARY KEY,
    match_key VARCHAR(80) NOT NULL,
    match_date DATE NOT NULL,
    runs INTEGER NOT NULL CHECK (runs >= 0),
    wickets INTEGER NOT NULL CHECK (wickets BETWEEN 0 AND 9),
    legal_balls INTEGER NOT NULL CHECK (legal_balls BETWEEN 0 AND 119),
    target_runs INTEGER NOT NULL CHECK (target_runs > runs),
    chase_won BOOLEAN NOT NULL,
    imported_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_ml_training_match_date ON ml_training_samples(match_date, match_key);
