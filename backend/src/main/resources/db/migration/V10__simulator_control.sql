CREATE TABLE match_simulator_control (
    match_id UUID PRIMARY KEY REFERENCES matches(id) ON DELETE CASCADE,
    automatic_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO match_simulator_control (match_id, automatic_enabled)
SELECT id, TRUE FROM matches WHERE public_id = 'demo'
ON CONFLICT (match_id) DO NOTHING;

