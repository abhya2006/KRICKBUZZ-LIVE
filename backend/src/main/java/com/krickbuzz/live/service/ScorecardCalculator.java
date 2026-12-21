package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.ScorecardDto;
import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds a scorecard from the recorded deliveries of one demo cycle. */
public final class ScorecardCalculator {
    private ScorecardCalculator() { }

    public static ScorecardDto calculate(int cycle, long sequence, List<Ball> balls) {
        Map<Integer, List<Ball>> byInnings = new LinkedHashMap<>();
        for (Ball ball : balls) byInnings.computeIfAbsent(ball.getInnings(), ignored -> new ArrayList<>()).add(ball);
        List<ScorecardDto.Innings> innings = new ArrayList<>();
        byInnings.forEach((number, deliveries) -> innings.add(innings(number, deliveries)));
        return new ScorecardDto(cycle, sequence, innings, null);
    }

    private static ScorecardDto.Innings innings(int number, List<Ball> balls) {
        Map<String, Batting> batting = new LinkedHashMap<>();
        Map<String, Bowling> bowling = new LinkedHashMap<>();
        Map<String, Integer> extras = new LinkedHashMap<>();
        Map<Integer, Over> overs = new LinkedHashMap<>();
        int fourRuns = 0, sixRuns = 0, extraRuns = 0, cumulative = 0;
        for (ExtraType type : ExtraType.values()) extras.put(type.name(), 0);
        for (Ball ball : balls) {
            Over over = overs.computeIfAbsent(ball.getOverNumber(), ignored -> new Over());
            int runs = ball.getRuns() + ball.getExtras();
            over.runs += runs;
            over.wickets += ball.getIsWicket() ? 1 : 0;
            over.legalBalls += ball.getLegal() ? 1 : 0;
            cumulative += runs;
            over.cumulative = cumulative;
            if (ball.getRuns() == 4) fourRuns += 4;
            else if (ball.getRuns() == 6) sixRuns += 6;
            else over.otherBatRuns += ball.getRuns();
            extraRuns += ball.getExtras();
            Batting batter = batting.computeIfAbsent(ball.getBatsmanName(), ignored -> new Batting());
            if (ball.getNonStrikerName() != null) batting.computeIfAbsent(ball.getNonStrikerName(), ignored -> new Batting());
            batter.runs += ball.getRuns();
            if (ball.getLegal()) batter.balls++;
            if (ball.getRuns() == 4) batter.fours++;
            if (ball.getRuns() == 6) batter.sixes++;
            if (ball.getIsWicket()) {
                String dismissed = ball.getDismissedPlayer() == null ? ball.getBatsmanName() : ball.getDismissedPlayer();
                batting.computeIfAbsent(dismissed, ignored -> new Batting()).dismissal =
                        ball.getDismissalType() == null ? "Wicket" : ball.getDismissalType().name().replace('_', ' ');
            }
            if (ball.getExtraType() != null) extras.merge(ball.getExtraType().name(), ball.getExtras(), Integer::sum);
            Bowling bowler = bowling.computeIfAbsent(ball.getBowlerName(), ignored -> new Bowling());
            if (ball.getLegal()) bowler.balls++;
            bowler.runs += ball.getRuns();
            if (ball.getExtraType() == ExtraType.WIDE || ball.getExtraType() == ExtraType.NO_BALL) bowler.runs += ball.getExtras();
            if (ball.getIsWicket() && ball.getDismissalType() != DismissalType.RUN_OUT
                    && ball.getDismissalType() != DismissalType.RETIRED_HURT) bowler.wickets++;
        }
        Ball last = balls.getLast();
        ScoreState score = new ScoreState(last.getCycleNumber(), number, last.getInningsRuns(),
                last.getInningsWickets(), last.getLegalBalls(), last.getTargetRuns());
        int remaining = Math.max(0, 120 - score.legalBalls());
        Double required = score.target() == null || remaining == 0 ? null
                : Math.round(Math.max(0, score.target() - score.runs()) * 600.0 / remaining) / 100.0;
        var batters = batting.entrySet().stream().map(e -> new ScorecardDto.Batter(e.getKey(), e.getValue().runs,
                e.getValue().balls, e.getValue().fours, e.getValue().sixes, e.getValue().dismissal)).toList();
        var bowlers = bowling.entrySet().stream().map(e -> {
            Bowling b = e.getValue();
            return new ScorecardDto.Bowler(e.getKey(), b.balls, (b.balls / 6) + "." + (b.balls % 6),
                    b.runs, b.wickets, b.balls == 0 ? 0 : Math.round(b.runs * 600.0 / b.balls) / 100.0);
        }).toList();
        var overSummary = overs.entrySet().stream().map(e -> new ScorecardDto.Over(e.getKey(), e.getValue().runs,
                e.getValue().wickets, e.getValue().legalBalls, e.getValue().cumulative)).toList();
        int otherRuns = overs.values().stream().mapToInt(o -> o.otherBatRuns).sum();
        return new ScorecardDto.Innings(number, score.runs(), score.wickets(), score.legalBalls(), score.overs(),
                score.runRate(), score.target(), required, extras, batters, bowlers, overSummary,
                new ScorecardDto.RunMix(fourRuns, sixRuns, otherRuns, extraRuns));
    }

    private static final class Batting { int runs, balls, fours, sixes; String dismissal; }
    private static final class Bowling { int balls, runs, wickets; }
    private static final class Over { int runs, wickets, legalBalls, cumulative, otherBatRuns; }
}
