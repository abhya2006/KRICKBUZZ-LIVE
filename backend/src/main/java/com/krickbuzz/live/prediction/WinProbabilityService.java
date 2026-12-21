package com.krickbuzz.live.prediction;

import com.krickbuzz.live.entity.MatchFormat;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.repository.MatchRepository;
import com.krickbuzz.live.repository.TrainingSampleRepository;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class WinProbabilityService {
    private final NamedParameterJdbcTemplate jdbc;
    private final BallRepository balls;
    private final MatchRepository matches;
    private final DeliveryService deliveries;
    private final TrainingSampleRepository trainingSamples;
    private final Map<UUID, Fit> cache = new HashMap<>();
    public WinProbabilityService(NamedParameterJdbcTemplate jdbc, BallRepository balls,
                                 MatchRepository matches, DeliveryService deliveries,
                                 TrainingSampleRepository trainingSamples) {
        this.jdbc = jdbc; this.balls = balls; this.matches = matches; this.deliveries = deliveries;
        this.trainingSamples = trainingSamples;
    }

    public record Estimate(String status, String homeTeam, String awayTeam, Double homeProbability,
                           Double awayProbability, String method, int trainingMatches, Double validationBrier,
                           Integer projectedTarget, long sequence, String trainingSource) {}
    private record Row(int cycle, int runs, int wickets, int balls, int target, boolean won) {
        ChaseModel.Sample sample() { return new ChaseModel.Sample(runs, wickets, balls, target, won); }
    }
    private record Fit(ChaseModel model, int matches, double brier, double meanTarget, Instant at, String source) {}

    @Transactional(readOnly = true)
    public Estimate estimate(String id) {
        var ref = deliveries.resolve(id);
        var match = matches.findById(ref.id()).orElseThrow();
        String home = match.getHomeTeam(), away = match.getAwayTeam();
        var last = balls.findTopByMatchIdOrderBySequenceNumberDesc(ref.id()).orElse(null);
        long seq = last == null ? 0 : last.getSequenceNumber();
        if (match.getFormat() != MatchFormat.T20 || last == null)
            return new Estimate("unavailable", home, away, null, null, "T20 logistic regression", 0, null, null, seq, "Waiting for a completed match");
        if (last.getInnings() == 2 && last.getTargetRuns() != null &&
                (last.getInningsRuns() >= last.getTargetRuns() || last.getLegalBalls() >= 120 || last.getInningsWickets() >= 10)) {
            if (last.getInningsRuns() == last.getTargetRuns() - 1)
                return new Estimate("tie", home, away, 50.0, 50.0, "Match tied", 0, null, last.getTargetRuns(), seq, "Final score");
            double awayWin = last.getInningsRuns() >= last.getTargetRuns() ? 100 : 0;
            return new Estimate("result", home, away, 100 - awayWin, awayWin, "Completed innings", 0, null, last.getTargetRuns(), seq, "Final score");
        }
        Fit fit = fit(ref.id());
        if (fit == null) return new Estimate("insufficient_data", home, away, null, null,
                "At least 10 completed decisive chases or training data required", 0, null, null, seq, "No trained dataset");
        int target;
        double awayWin;
        if (last.getInnings() == 2 && last.getTargetRuns() != null) {
            target = last.getTargetRuns();
            awayWin = fit.model().probability(last.getInningsRuns(), last.getInningsWickets(), last.getLegalBalls(), target);
        } else {
            // Shrink the first-innings projection toward the historical mean using a 30-ball prior.
            double projected = (last.getInningsRuns() + 30 * (fit.meanTarget() - 1) / 120.0)
                    * 120 / (last.getLegalBalls() + 30.0);
            target = Math.max(1, (int)Math.round(projected) + 1);
            awayWin = fit.model().probability(0, 0, 0, target);
        }
        double awayPct = Math.round(awayWin * 1000) / 10.0;
        return new Estimate("estimated", home, away, Math.round((100 - awayPct) * 10) / 10.0, awayPct,
                fit.source().startsWith("Uploaded") ? "Logistic regression · your match data" : "Logistic regression · demo history",
                fit.matches(), Math.round(fit.brier() * 1000) / 1000.0, target, seq, fit.source());
    }

    private synchronized Fit fit(UUID matchId) {
        Fit previous = cache.get(matchId);
        if (previous != null && previous.at().isAfter(Instant.now().minusSeconds(60))) return previous;
        var uploaded = trainingSamples.load();
        if (uploaded != null) {
            var games = uploaded.samples().stream().map(TrainingSample::matchKey).distinct().toList();
            if (games.size() < 10) return null;
            int split = Math.max(1, (int)(games.size() * .8));
            var trainingGames = new java.util.HashSet<>(games.subList(0, split));
            var training = uploaded.samples().stream().filter(s -> trainingGames.contains(s.matchKey()))
                    .map(TrainingSample::modelSample).toList();
            var validation = uploaded.samples().stream().filter(s -> !trainingGames.contains(s.matchKey()))
                    .map(TrainingSample::modelSample).toList();
            Fit result = fitSamples(training, validation, games.size(), uploaded.samples().stream()
                    .mapToInt(TrainingSample::target).average().orElse(160), "Uploaded training data");
            cache.put(matchId, result);
            return result;
        }
        var rows = jdbc.query("""
            WITH completed AS (
              SELECT DISTINCT ON (cycle_number) cycle_number, innings_runs AS final_runs, target_runs
              FROM balls WHERE match_id = :id AND innings = 2 AND target_runs IS NOT NULL
                AND (innings_runs >= target_runs OR legal_balls >= 120 OR innings_wickets >= 10)
              ORDER BY cycle_number DESC, sequence_number DESC LIMIT 250
            ), snapshots AS (
              SELECT DISTINCT ON (b.cycle_number, (b.legal_balls / 12))
                b.cycle_number, b.innings_runs, b.innings_wickets, b.legal_balls, c.target_runs,
                (c.final_runs >= c.target_runs) AS won
              FROM balls b JOIN completed c ON c.cycle_number = b.cycle_number
              WHERE b.match_id = :id AND b.innings = 2 AND c.final_runs <> c.target_runs - 1
                AND b.legal_balls < 120 AND b.innings_wickets < 10 AND b.innings_runs < c.target_runs
              ORDER BY b.cycle_number, (b.legal_balls / 12), b.sequence_number
            ) SELECT * FROM snapshots ORDER BY cycle_number, legal_balls
            """, Map.of("id", matchId), (rs, n) -> new Row(rs.getInt("cycle_number"), rs.getInt("innings_runs"),
                rs.getInt("innings_wickets"), rs.getInt("legal_balls"), rs.getInt("target_runs"), rs.getBoolean("won")));
        var cycles = rows.stream().map(Row::cycle).distinct().sorted().toList();
        if (cycles.size() < 10) return null;
        int split = Math.max(1, (int)(cycles.size() * .8));
        var trainingCycles = new java.util.HashSet<>(cycles.subList(0, split));
        var train = rows.stream().filter(r -> trainingCycles.contains(r.cycle())).map(Row::sample).toList();
        var validation = rows.stream().filter(r -> !trainingCycles.contains(r.cycle())).map(Row::sample).toList();
        double meanTarget = rows.stream().collect(java.util.stream.Collectors.toMap(Row::cycle, Row::target, (a,b) -> a))
                .values().stream().mapToInt(Integer::intValue).average().orElse(160);
        Fit result = fitSamples(train, validation, cycles.size(), meanTarget, "Demo simulator history");
        cache.put(matchId, result);
        return result;
    }

    private Fit fitSamples(List<ChaseModel.Sample> train, List<ChaseModel.Sample> validation,
                           int matches, double meanTarget, String source) {
        ChaseModel validationModel = ChaseModel.train(train);
        double brier = validation.stream().mapToDouble(sample -> {
            double error = validationModel.probability(sample.runs(), sample.wickets(), sample.balls(), sample.target())
                    - (sample.won() ? 1 : 0);
            return error * error;
        }).average().orElse(0);
        return new Fit(ChaseModel.train(java.util.stream.Stream.concat(train.stream(), validation.stream()).toList()),
                matches, brier, meanTarget, Instant.now(), source);
    }

    public synchronized void invalidateTrainingCache() { cache.clear(); }
}
