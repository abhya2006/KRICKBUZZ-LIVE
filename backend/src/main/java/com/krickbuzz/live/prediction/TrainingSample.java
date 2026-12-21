package com.krickbuzz.live.prediction;

import java.time.LocalDate;

public record TrainingSample(String matchKey, LocalDate matchDate, int runs, int wickets,
                             int legalBalls, int target, boolean chaseWon) {
    public ChaseModel.Sample modelSample() {
        return new ChaseModel.Sample(runs, wickets, legalBalls, target, chaseWon);
    }
}
