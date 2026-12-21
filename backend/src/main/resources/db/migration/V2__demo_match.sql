ALTER TABLE matches ADD COLUMN public_id VARCHAR(80);
ALTER TABLE matches ADD CONSTRAINT uq_matches_public_id UNIQUE (public_id);

INSERT INTO matches (id, public_id, title, home_team, away_team, venue, format, status, scheduled_at)
VALUES ('43eaa195-120c-4b1c-80cc-5a45f916d101', 'demo', 'India vs Australia — Demo',
        'India', 'Australia', 'Melbourne Cricket Ground', 'T20', 'SCHEDULED', '2030-01-01T14:00:00Z');
