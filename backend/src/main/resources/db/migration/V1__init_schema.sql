-- =============================================================================
-- KRICKBUZZ LIVE — Phase 1 initial schema
-- Tables: users, matches, balls, predictions, chat_messages
-- Managed by Flyway. Never edit a migration that has already been applied —
-- add a new V2__*.sql file instead.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- users
-- -----------------------------------------------------------------------------
CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username      VARCHAR(50)  NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name  VARCHAR(100),
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    avatar_url    VARCHAR(500),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('USER', 'ADMIN'))
);

-- -----------------------------------------------------------------------------
-- matches
-- -----------------------------------------------------------------------------
CREATE TABLE matches (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title          VARCHAR(150) NOT NULL,
    home_team      VARCHAR(100) NOT NULL,
    away_team      VARCHAR(100) NOT NULL,
    venue          VARCHAR(150),
    format         VARCHAR(20)  NOT NULL DEFAULT 'T20',
    status         VARCHAR(20)  NOT NULL DEFAULT 'SCHEDULED',
    scheduled_at   TIMESTAMPTZ  NOT NULL,
    started_at     TIMESTAMPTZ,
    ended_at       TIMESTAMPTZ,
    toss_details   VARCHAR(255),
    result_summary VARCHAR(500),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_matches_format CHECK (format IN ('T20', 'ODI', 'TEST', 'T10', 'OTHER')),
    CONSTRAINT chk_matches_status CHECK (status IN ('SCHEDULED', 'LIVE', 'COMPLETED', 'ABANDONED', 'CANCELLED'))
);

CREATE INDEX idx_matches_status ON matches (status);
CREATE INDEX idx_matches_scheduled_at ON matches (scheduled_at);

-- -----------------------------------------------------------------------------
-- balls — one row per delivery (ball-by-ball data)
-- over_number is 1-based; ball_number is the 1-based delivery sequence in
-- that over (extras are recorded on the delivery they occurred).
-- -----------------------------------------------------------------------------
CREATE TABLE balls (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    match_id         UUID         NOT NULL,
    innings          INTEGER      NOT NULL,
    over_number      INTEGER      NOT NULL,
    ball_number      INTEGER      NOT NULL,
    batsman_name     VARCHAR(100) NOT NULL,
    bowler_name      VARCHAR(100) NOT NULL,
    runs             INTEGER      NOT NULL DEFAULT 0,
    extras           INTEGER      NOT NULL DEFAULT 0,
    extra_type       VARCHAR(20),
    is_wicket        BOOLEAN      NOT NULL DEFAULT FALSE,
    dismissal_type   VARCHAR(30),
    dismissed_player VARCHAR(100),
    commentary       VARCHAR(1000),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_balls_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT chk_balls_innings CHECK (innings IN (1, 2)),
    CONSTRAINT chk_balls_over_number CHECK (over_number >= 1),
    CONSTRAINT chk_balls_ball_number CHECK (ball_number >= 1),
    CONSTRAINT chk_balls_runs CHECK (runs >= 0),
    CONSTRAINT chk_balls_extras CHECK (extras >= 0),
    CONSTRAINT chk_balls_extra_type CHECK (extra_type IS NULL OR extra_type IN ('WIDE', 'NO_BALL', 'BYE', 'LEG_BYE')),
    CONSTRAINT chk_balls_dismissal_type CHECK (
        dismissal_type IS NULL OR dismissal_type IN (
            'BOWLED', 'CAUGHT', 'LBW', 'RUN_OUT', 'STUMPED', 'HIT_WICKET', 'RETIRED_HURT', 'OTHER'
        )
    )
);

CREATE INDEX idx_balls_match_innings ON balls (match_id, innings);
CREATE INDEX idx_balls_bowler ON balls (bowler_name);

-- -----------------------------------------------------------------------------
-- predictions — a fan's call on a match or a specific delivery
-- -----------------------------------------------------------------------------
CREATE TABLE predictions (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID         NOT NULL,
    match_id         UUID         NOT NULL,
    ball_id          UUID,
    type             VARCHAR(30)  NOT NULL,
    prediction_value VARCHAR(255) NOT NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    points_awarded   INTEGER      NOT NULL DEFAULT 0,
    resolved_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT fk_predictions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_predictions_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_predictions_ball FOREIGN KEY (ball_id) REFERENCES balls (id) ON DELETE SET NULL,
    CONSTRAINT chk_predictions_type CHECK (
        type IN ('MATCH_WINNER', 'NEXT_BALL_OUTCOME', 'TOP_RUN_SCORER', 'TOP_WICKET_TAKER', 'OTHER')
    ),
    CONSTRAINT chk_predictions_status CHECK (status IN ('PENDING', 'WON', 'LOST', 'VOID')),
    CONSTRAINT chk_predictions_points CHECK (points_awarded >= 0)
);

CREATE INDEX idx_predictions_user ON predictions (user_id);
CREATE INDEX idx_predictions_match ON predictions (match_id);

-- -----------------------------------------------------------------------------
-- chat_messages — fan chat; match_id NULL means the global lobby
-- -----------------------------------------------------------------------------
CREATE TABLE chat_messages (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    match_id     UUID,
    user_id      UUID          NOT NULL,
    content      VARCHAR(1000) NOT NULL,
    message_type VARCHAR(20)   NOT NULL DEFAULT 'TEXT',
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_chat_messages_match FOREIGN KEY (match_id) REFERENCES matches (id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_messages_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_chat_messages_type CHECK (message_type IN ('TEXT', 'SYSTEM'))
);

CREATE INDEX idx_chat_messages_match_created ON chat_messages (match_id, created_at);
CREATE INDEX idx_chat_messages_user ON chat_messages (user_id);
