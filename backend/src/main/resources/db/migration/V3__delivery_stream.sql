ALTER TABLE balls ADD COLUMN sequence_number BIGINT;
ALTER TABLE balls ADD COLUMN cycle_number INTEGER NOT NULL DEFAULT 1;
ALTER TABLE balls ADD COLUMN legal BOOLEAN;
ALTER TABLE balls ADD COLUMN innings_runs INTEGER;
ALTER TABLE balls ADD COLUMN innings_wickets INTEGER;
ALTER TABLE balls ADD COLUMN legal_balls INTEGER;
ALTER TABLE balls ADD COLUMN target_runs INTEGER;

WITH numbered AS (
    SELECT id, row_number() OVER (PARTITION BY match_id ORDER BY created_at, id) AS seq
    FROM balls
)
UPDATE balls b SET sequence_number = n.seq,
    legal = coalesce(b.extra_type NOT IN ('WIDE', 'NO_BALL'), true)
FROM numbered n WHERE b.id = n.id;

WITH scores AS (
    SELECT id,
      sum(runs + extras) OVER w AS total_runs,
      sum(CASE WHEN is_wicket THEN 1 ELSE 0 END) OVER w AS wickets,
      sum(CASE WHEN legal THEN 1 ELSE 0 END) OVER w AS balls
    FROM balls
    WINDOW w AS (PARTITION BY match_id, innings ORDER BY sequence_number ROWS UNBOUNDED PRECEDING)
)
UPDATE balls b SET innings_runs = s.total_runs, innings_wickets = s.wickets, legal_balls = s.balls
FROM scores s WHERE b.id = s.id;

ALTER TABLE balls ALTER COLUMN sequence_number SET NOT NULL;
ALTER TABLE balls ALTER COLUMN legal SET NOT NULL;
ALTER TABLE balls ALTER COLUMN innings_runs SET NOT NULL;
ALTER TABLE balls ALTER COLUMN innings_wickets SET NOT NULL;
ALTER TABLE balls ALTER COLUMN legal_balls SET NOT NULL;
ALTER TABLE balls ADD CONSTRAINT uq_balls_match_sequence UNIQUE (match_id, sequence_number);
ALTER TABLE balls ADD CONSTRAINT chk_balls_sequence CHECK (sequence_number > 0);
ALTER TABLE balls ADD CONSTRAINT chk_balls_snapshot CHECK (
    cycle_number > 0 AND innings_runs >= 0 AND innings_wickets BETWEEN 0 AND 10 AND legal_balls >= 0
);
