CREATE TABLE request_rate_limit_events (
    id BIGSERIAL PRIMARY KEY,
    identity_hash CHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_request_rate_limit_identity_created
    ON request_rate_limit_events (identity_hash, created_at DESC);
