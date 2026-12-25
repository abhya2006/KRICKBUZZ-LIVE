ALTER TABLE match_players
    ADD COLUMN photo_url VARCHAR(500),
    ADD COLUMN career_matches INTEGER CHECK (career_matches IS NULL OR career_matches >= 0),
    ADD COLUMN career_runs INTEGER CHECK (career_runs IS NULL OR career_runs >= 0),
    ADD COLUMN career_wickets INTEGER CHECK (career_wickets IS NULL OR career_wickets >= 0),
    ADD COLUMN career_catches INTEGER CHECK (career_catches IS NULL OR career_catches >= 0);

ALTER TABLE balls ADD COLUMN fielder_name VARCHAR(100);
CREATE INDEX idx_balls_match_cycle_fielder ON balls(match_id, cycle_number, fielder_name) WHERE fielder_name IS NOT NULL;
