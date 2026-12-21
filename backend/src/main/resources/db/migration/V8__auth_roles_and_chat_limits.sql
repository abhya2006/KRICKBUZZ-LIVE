ALTER TABLE users DROP CONSTRAINT chk_users_role;
UPDATE users SET role = 'FAN' WHERE role = 'USER';
ALTER TABLE users ALTER COLUMN role SET DEFAULT 'FAN';
ALTER TABLE users ADD CONSTRAINT chk_users_role CHECK (role IN ('FAN', 'ADMIN'));

CREATE TABLE chat_rate_limit_events (
    id BIGSERIAL PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_rate_limit_user_created ON chat_rate_limit_events(user_id, created_at DESC);
