package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.LeaderboardEntry;
import com.krickbuzz.live.dto.PredictionWindow;
import com.krickbuzz.live.engine.OverBucket;
import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.Prediction;
import com.krickbuzz.live.entity.PredictionStatus;
import com.krickbuzz.live.entity.PredictionType;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.repository.PredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class PredictionService {
    private final PredictionRepository predictions;
    private final BallRepository balls;

    public PredictionService(PredictionRepository predictions, BallRepository balls) {
        this.predictions = predictions;
        this.balls = balls;
    }

    /** Called inside the delivery transaction when an over or innings ends. */
    public void settleCompleted(UUID matchId, Ball last) {
        ScoreState next = ScoreState.beforeNext(last);
        var nextOver = new PredictionWindow.Over(next.cycle(), next.innings(), next.nextOver());
        for (Prediction prediction : predictions.findByMatchIdAndTypeAndStatus(
                matchId, PredictionType.OVER_RUNS, PredictionStatus.PENDING)) {
            var target = new PredictionWindow.Over(prediction.getCycleNumber(), prediction.getInningsNumber(), prediction.getOverNumber());
            if (compare(target, nextOver) >= 0) continue;
            Long runs = balls.sumOverRuns(matchId, target.cycle(), target.innings(), target.over());
            if (runs == null) continue;
            OverBucket bucket = OverBucket.valueOf(prediction.getPredictionValue());
            int points = bucket.pointsFor(runs);
            prediction.setPointsAwarded(points);
            prediction.setStatus(points == 10 ? PredictionStatus.WON : PredictionStatus.LOST);
            prediction.setResolvedAt(Instant.now());
        }
    }

    private int compare(PredictionWindow.Over a, PredictionWindow.Over b) {
        return Comparator.comparingInt(PredictionWindow.Over::cycle)
                .thenComparingInt(PredictionWindow.Over::innings)
                .thenComparingInt(PredictionWindow.Over::over).compare(a, b);
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntry> leaderboard(UUID matchId) {
        var rows = predictions.leaderboard(matchId, PredictionType.OVER_RUNS, PredictionStatus.WON);
        rows.sort(Comparator.comparingLong((PredictionRepository.LeaderboardRow row) -> row.getPoints()).reversed()
                .thenComparing(PredictionRepository.LeaderboardRow::getUsername));
        List<LeaderboardEntry> result = new ArrayList<>();
        long previousPoints = -1;
        int rank = 0;
        for (var row : rows) {
            if (row.getPoints() != previousPoints) rank = result.size() + 1;
            previousPoints = row.getPoints();
            String name = row.getDisplayName() == null || row.getDisplayName().isBlank() ? row.getUsername() : row.getDisplayName();
            result.add(new LeaderboardEntry(rank, row.getUserId(), name, row.getPoints(), row.getCorrect()));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PredictionWindow window(UUID matchId) {
        Ball last = balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId).orElse(null);
        if (last == null) return new PredictionWindow(null, new PredictionWindow.Over(1, 1, 1), null);
        var current = new PredictionWindow.Over(last.getCycleNumber(), last.getInnings(), last.getOverNumber());
        ScoreState next = ScoreState.beforeNext(last);
        boolean newOver = next.cycle() != current.cycle() || next.innings() != current.innings() || next.nextOver() != current.over();
        var upcoming = newOver ? new PredictionWindow.Over(next.cycle(), next.innings(), next.nextOver())
                : new PredictionWindow.Over(current.cycle(), current.innings(), current.over() + 1);
        if (upcoming.over() > 20) upcoming = new PredictionWindow.Over(current.innings() == 2 ? current.cycle() + 1 : current.cycle(),
                current.innings() == 2 ? 1 : 2, 1);
        int ticks = newOver ? 1 : 7 - last.getLegalBalls() % 6;
        return new PredictionWindow(current, upcoming, last.getCreatedAt().plus(ticks * 2500L, ChronoUnit.MILLIS));
    }
}
