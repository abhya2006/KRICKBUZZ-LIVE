package com.krickbuzz.live.ai;

import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.repository.BallRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class MatchFactsService {
    private final BallRepository balls;
    public MatchFactsService(BallRepository balls) { this.balls = balls; }

    @Transactional(readOnly = true)
    public Facts verified(UUID matchId, String question) {
        String q = question.toLowerCase(Locale.ROOT);
        boolean top = matches(q, "top scor(er|ing)|highest scor(er|ing)|most (batting )?runs|leading (batter|scorer)");
        boolean rate = matches(q, "run[ -]?rate|scoring rate|rr");
        boolean wickets = matches(q, "wickets?|dismissals?");
        boolean overs = matches(q, "overs?|balls bowled|legal balls");
        String scoreQuestion = q.replaceAll("\\b(?:most (?:batting )?runs|top scor(?:er|ing)|highest scor(?:er|ing)|leading (?:batter|scorer))\\b", " ");
        boolean runs = matches(scoreQuestion, "runs|total score|current score|score");
        if (!(top || rate || wickets || overs || runs)) return new Facts(null, null, Map.of());
        var ball = balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId).orElse(null);
        if (ball == null) return new Facts(0, 0, Map.of());
        var facts = new LinkedHashMap<String, String>();
        if (top) {
            var batters = balls.batterRuns(matchId, ball.getCycleNumber(), ball.getInnings(), ball.getSequenceNumber());
            if (!batters.isEmpty()) {
                long highest = batters.getFirst().getRuns();
                String names = batters.stream().filter(b -> b.getRuns() == highest)
                        .map(BallRepository.BatterRuns::getName).collect(java.util.stream.Collectors.joining(" and "));
                facts.put("TOP_SCORER", names + " (" + highest + " batter runs)");
            }
        }
        if (runs) facts.put("RUNS", String.valueOf(ball.getInningsRuns()));
        if (wickets) facts.put("WICKETS", String.valueOf(ball.getInningsWickets()));
        if (overs) facts.put("OVERS", new ScoreState(ball.getCycleNumber(), ball.getInnings(), ball.getInningsRuns(),
                ball.getInningsWickets(), ball.getLegalBalls(), ball.getTargetRuns()).overs());
        if (rate) {
            var score = new ScoreState(ball.getCycleNumber(), ball.getInnings(), ball.getInningsRuns(),
                    ball.getInningsWickets(), ball.getLegalBalls(), ball.getTargetRuns());
            facts.put("RUN_RATE", ball.getLegalBalls() == 0 ? "unavailable before a legal ball" : String.format(Locale.ROOT, "%.2f", score.runRate()));
        }
        return new Facts(ball.getCycleNumber(), ball.getInnings(), facts);
    }

    private boolean matches(String text, String expression) {
        return Pattern.compile("\\b(?:" + expression + ")\\b").matcher(text).find();
    }

    public record Facts(Integer cycle, Integer innings, Map<String, String> values) {}
}
