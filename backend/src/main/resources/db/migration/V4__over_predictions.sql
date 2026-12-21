ALTER TABLE predictions ADD COLUMN cycle_number INTEGER;
ALTER TABLE predictions ADD COLUMN innings_number INTEGER;
ALTER TABLE predictions ADD COLUMN over_number INTEGER;
ALTER TABLE predictions DROP CONSTRAINT chk_predictions_type;
ALTER TABLE predictions ADD CONSTRAINT chk_predictions_type CHECK (
    type IN ('MATCH_WINNER', 'NEXT_BALL_OUTCOME', 'TOP_RUN_SCORER', 'TOP_WICKET_TAKER', 'OTHER', 'OVER_RUNS')
);
ALTER TABLE predictions ADD CONSTRAINT chk_over_prediction CHECK (
    type <> 'OVER_RUNS' OR (cycle_number IS NOT NULL AND cycle_number > 0
        AND innings_number IS NOT NULL AND innings_number BETWEEN 1 AND 2
        AND over_number IS NOT NULL AND over_number BETWEEN 1 AND 20
        AND prediction_value IN ('LOW', 'MEDIUM', 'HIGH'))
);
CREATE UNIQUE INDEX uq_prediction_user_over ON predictions
    (user_id, match_id, cycle_number, innings_number, over_number) WHERE type = 'OVER_RUNS';
