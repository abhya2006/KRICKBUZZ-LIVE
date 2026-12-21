CREATE TABLE ball_commentary_jobs (
    ball_id UUID PRIMARY KEY REFERENCES balls(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lease_until TIMESTAMPTZ,
    claim_token UUID,
    commentary VARCHAR(500),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
INSERT INTO ball_commentary_jobs (ball_id) SELECT id FROM balls;
CREATE INDEX idx_commentary_jobs_pending ON ball_commentary_jobs(status, next_attempt_at);
