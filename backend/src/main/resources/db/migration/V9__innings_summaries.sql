CREATE TABLE innings_summaries (
    id UUID PRIMARY KEY,
    match_id UUID NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    cycle_number INTEGER NOT NULL,
    innings_number INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    highlight_one VARCHAR(400),
    highlight_two VARCHAR(400),
    highlight_three VARCHAR(400),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_innings_summary UNIQUE(match_id, cycle_number, innings_number),
    CONSTRAINT chk_innings_summary_status CHECK (status IN ('PENDING', 'PROCESSING', 'DONE', 'UNAVAILABLE', 'FAILED'))
);
CREATE INDEX idx_innings_summary_pending ON innings_summaries(status, next_attempt_at);
