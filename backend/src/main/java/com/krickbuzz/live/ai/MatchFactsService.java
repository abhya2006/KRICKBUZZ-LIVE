package com.krickbuzz.live.ai;

import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.repository.BallRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class MatchFactsService {
    private static final Pattern INNINGS = Pattern.compile(
            "\\b(?:(?:in|for|of|from|during) (?:the )?)?(?:innings (?<number>[12])|(?<ordinal>first|1st|second|2nd|current|latest) innings)\\b(?:'s|')?");
    private static final Pattern QUESTION_START = Pattern.compile(
            "^(?:(?:what|who) (?:is|are|was|were) |(?:what|who)'s |how many |show (?:me )?|tell me |give me )?(?:the )?");
    private static final Pattern QUESTION_END = Pattern.compile(
            "(?: (?:were scored|have been scored|were taken|were bowled|have been bowled|have fallen|fell|so far|right now))+$");
    private final BallRepository balls;
    public MatchFactsService(BallRepository balls) { this.balls = balls; }

    @Transactional(readOnly = true)
    public Facts verified(UUID matchId, String question) {
        String normalized = question.strip().toLowerCase(Locale.ROOT).replace('’', '\'')
                .replaceAll("\\s+", " ").replaceFirst("[?.!]+$", "");
        var scope = INNINGS.matcher(normalized);
        Integer innings = null;
        if (scope.find()) {
            String label = scope.group("number") != null ? scope.group("number") : scope.group("ordinal");
            innings = switch (label) {
                case "first", "1st", "1" -> 1;
                case "second", "2nd", "2" -> 2;
                default -> null;
            };
            if (scope.find()) return new Facts(null, null, Map.of());
            normalized = scope.replaceFirst(" ").replaceAll("\\s+", " ").replaceFirst("^\\s*,", "").trim();
        }
        var fields = new LinkedHashSet<String>();
        for (String part : normalized.split("\\s*(?:,\\s*(?:and\\s+)?|\\band\\b)\\s*", -1)) {
            String topic = QUESTION_END.matcher(QUESTION_START.matcher(part).replaceFirst("")).replaceFirst("");
            String field = switch (topic) {
                case "top scorer", "highest scorer", "leading batter", "leading scorer",
                     "who scored the most runs", "who has scored the most runs" -> "TOP_SCORER";
                case "runs", "score", "current score", "total runs", "total score" -> "RUNS";
                case "wickets", "wickets lost", "dismissals" -> "WICKETS";
                case "overs", "overs bowled" -> "OVERS";
                case "legal balls", "legal balls bowled", "balls bowled" -> "LEGAL_BALLS";
                case "run rate", "run-rate", "runrate", "scoring rate", "rr" -> "RUN_RATE";
                default -> null;
            };
            if (field == null) return new Facts(null, null, Map.of());
            fields.add(field);
        }
        var latest = balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId).orElse(null);
        if (latest == null) return new Facts(0, 0, Map.of());
        var ball = innings == null || innings.equals(latest.getInnings()) ? latest
                : balls.findTopByMatchIdAndCycleNumberAndInningsAndSequenceNumberLessThanEqualOrderBySequenceNumberDesc(
                        matchId, latest.getCycleNumber(), innings, latest.getSequenceNumber()).orElse(null);
        if (ball == null) return new Facts(latest.getCycleNumber(), innings, Map.of());
        var facts = new LinkedHashMap<String, String>();
        if (fields.contains("TOP_SCORER")) {
            var batters = balls.batterRuns(matchId, ball.getCycleNumber(), ball.getInnings(), ball.getSequenceNumber());
            if (!batters.isEmpty()) {
                long highest = batters.getFirst().getRuns();
                String names = batters.stream().filter(b -> b.getRuns() == highest)
                        .map(BallRepository.BatterRuns::getName).collect(java.util.stream.Collectors.joining(" and "));
                facts.put("TOP_SCORER", names + " (" + highest + " batter runs)");
            }
        }
        var score = new ScoreState(ball.getCycleNumber(), ball.getInnings(), ball.getInningsRuns(),
                ball.getInningsWickets(), ball.getLegalBalls(), ball.getTargetRuns());
        if (fields.contains("RUNS")) facts.put("RUNS", String.valueOf(score.runs()));
        if (fields.contains("WICKETS")) facts.put("WICKETS", String.valueOf(score.wickets()));
        if (fields.contains("OVERS")) facts.put("OVERS", score.overs());
        if (fields.contains("LEGAL_BALLS")) facts.put("LEGAL_BALLS", String.valueOf(score.legalBalls()));
        if (fields.contains("RUN_RATE")) facts.put("RUN_RATE", score.legalBalls() == 0
                ? "unavailable before a legal ball" : String.format(Locale.ROOT, "%.2f", score.runRate()));
        return new Facts(ball.getCycleNumber(), ball.getInnings(), facts);
    }

    public record Facts(Integer cycle, Integer innings, Map<String, String> values) {}
}
