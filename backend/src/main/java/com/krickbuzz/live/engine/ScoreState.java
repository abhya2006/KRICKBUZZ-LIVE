package com.krickbuzz.live.engine;

import com.krickbuzz.live.entity.Ball;

/** Score after a delivery. Each demo cycle contains two 20-over innings. */
public record ScoreState(int cycle, int innings, int runs, int wickets, int legalBalls, Integer target) {
    public static ScoreState beforeNext(Ball previous) {
        if (previous == null) return new ScoreState(1, 1, 0, 0, 0, null);
        int cycle = previous.getCycleNumber();
        int innings = previous.getInnings();
        int runs = previous.getInningsRuns();
        int wickets = previous.getInningsWickets();
        int balls = previous.getLegalBalls();
        Integer target = previous.getTargetRuns();
        if (balls >= 120 || wickets >= 10 || (innings == 2 && target != null && runs >= target)) {
            return new ScoreState(innings == 2 ? cycle + 1 : cycle, innings == 2 ? 1 : 2,
                    0, 0, 0, innings == 1 ? runs + 1 : null);
        }
        return new ScoreState(cycle, innings, runs, wickets, balls, target);
    }

    public ScoreState apply(DeliveryOutcome outcome) {
        return new ScoreState(cycle, innings, runs + outcome.runs() + outcome.extras(),
                wickets + (outcome.wicket() ? 1 : 0), legalBalls + (outcome.legal() ? 1 : 0), target);
    }

    public int nextOver() { return legalBalls / 6 + 1; }
    public int nextBall() { return legalBalls % 6 + 1; }
    public String overs() { return (legalBalls / 6) + "." + (legalBalls % 6); }
    public double runRate() { return legalBalls == 0 ? 0 : Math.round(runs * 600.0 / legalBalls) / 100.0; }
}
