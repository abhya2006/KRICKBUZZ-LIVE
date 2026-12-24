package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.LeaderboardEntry;
import com.krickbuzz.live.dto.PredictionWindow;
import com.krickbuzz.live.engine.OverBucket;
import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.Prediction;
import com.krickbuzz.live.entity.PredictionStatus;
import com.krickbuzz.live.entity.PredictionType;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.entity.Match;
import com.krickbuzz.live.repository.MatchRepository;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.repository.PredictionRepository;
import com.krickbuzz.live.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
    private final MatchRepository matches;
    private final UserRepository users;

    public PredictionService(PredictionRepository predictions, BallRepository balls, MatchRepository matches, UserRepository users) {
        this.predictions = predictions;
        this.balls = balls;
        this.matches = matches;
        this.users = users;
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
            if (runs == null) {
                prediction.setPointsAwarded(0);
                prediction.setStatus(PredictionStatus.VOID);
            } else {
                OverBucket bucket = OverBucket.valueOf(prediction.getPredictionValue());
                int points = bucket.pointsFor(runs);
                prediction.setPointsAwarded(points);
                prediction.setStatus(points == 10 ? PredictionStatus.WON : PredictionStatus.LOST);
            }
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
        var rows = predictions.leaderboard(matchId, PredictionType.OVER_RUNS, PredictionStatus.WON, PredictionStatus.VOID);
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
        ScoreState next = ScoreState.beforeNext(last);
        var current = new PredictionWindow.Over(last.getCycleNumber(), last.getInnings(), last.getOverNumber());
        boolean inningsChanged = next.cycle() != current.cycle() || next.innings() != current.innings();
        boolean overComplete = last.getLegal() && last.getLegalBalls() > 0 && last.getLegalBalls() % 6 == 0;
        boolean deliveryAtBoundary = inningsChanged || overComplete;
        var upcoming = deliveryAtBoundary
                ? new PredictionWindow.Over(next.cycle(), next.innings(), next.nextOver())
                : current.over() < 20
                    ? new PredictionWindow.Over(current.cycle(), current.innings(), current.over() + 1)
                    : current.innings() == 1
                        ? new PredictionWindow.Over(current.cycle(), 2, 1)
                        : new PredictionWindow.Over(current.cycle() + 1, 1, 1);
        int ticks = deliveryAtBoundary ? 1 : 7 - last.getLegalBalls() % 6;
        return new PredictionWindow(current, upcoming, last.getCreatedAt().plus(ticks * 2500L, ChronoUnit.MILLIS));
    }

    @Transactional
    public PredictionReceipt submit(UUID matchId, UUID userId, int innings, int over, String submittedBucket) {
        Match match = matches.findForPrediction(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found."));
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account no longer exists."));
        OverBucket bucket;
        try { bucket = switch (submittedBucket) {
            case "0-5" -> OverBucket.LOW;
            case "6-10" -> OverBucket.MEDIUM;
            case "11+" -> OverBucket.HIGH;
            default -> throw new IllegalArgumentException();
        }; } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bucket must be 0-5, 6-10 or 11+.");
        }
        PredictionWindow target = window(match.getId());
        if (target.upcoming().innings() != innings || target.upcoming().over() != over)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That over has started or is no longer open for predictions.");
        Prediction prediction = new Prediction();
        prediction.setUser(user);
        prediction.setMatch(match);
        prediction.setType(PredictionType.OVER_RUNS);
        prediction.setPredictionValue(bucket.name());
        prediction.setCycleNumber(target.upcoming().cycle());
        prediction.setInningsNumber(innings);
        prediction.setOverNumber(over);
        try { predictions.saveAndFlush(prediction); }
        catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already predicted for this innings and over.");
        }
        return new PredictionReceipt(prediction.getId(), innings, over, submittedBucket, target.estimatedCloseAt());
    }

    public record PredictionReceipt(java.util.UUID id, int innings, int over, String bucket, Instant locksAt) {}
}
