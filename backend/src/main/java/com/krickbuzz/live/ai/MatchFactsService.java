package com.krickbuzz.live.ai;

import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.dto.ScorecardDto;
import com.krickbuzz.live.repository.MatchRepository;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.service.PlayerRoster;
import com.krickbuzz.live.service.ScorecardCalculator;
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
            "\\b(?:(?:in|for|of|from|during) (?:the )?)?(?:innings (?<number>[12])|(?<ordinal>first|1st|second|2nd|current|latest|pehli|pahli|dusri|doosri) innings)\\b(?:'s|')?");
    private static final Pattern QUESTION_START = Pattern.compile(
            "^(?:(?:what|who) (?:is|are|was|were) |(?:what|who)'s |how many |show (?:me )?|tell me |give me )?(?:the )?");
    private static final Pattern QUESTION_END = Pattern.compile(
            "(?: (?:were scored|have been scored|were taken|were bowled|have been bowled|have fallen|fell|so far|right now))+$");
    private static final Pattern FUTURE_QUESTION = Pattern.compile("\\b(tomorrow|next match|will score|will be|predict|prediction|what if)\\b");
    private static final Pattern UNSUPPORTED_SCOPE = Pattern.compile("\\bcycle\\s+\\d+\\b|\\binnings\\s+(?![12]\\b)\\d+\\b|\\bindia's\\b");
    private static final Pattern MATCH_SUMMARY = Pattern.compile(
            "\\b(match update|match situation|current situation|how is (?:the )?match going|what is happening|what's happening|who is dominating|who's dominating|who dominates|dominating right now|match summary|give me (?:a )?summary|summarize)\\b");
    private final BallRepository balls;
    private final MatchRepository matches;
    private final PlayerRoster roster;
    public static final String NO_DATA = "The recorded match data does not include enough information to answer that yet.";
    public MatchFactsService(BallRepository balls, MatchRepository matches, PlayerRoster roster) {
        this.balls = balls; this.matches = matches; this.roster = roster;
    }

    @Transactional(readOnly = true)
    public Facts verified(UUID matchId, String question) {
        String normalized = normalizeQuestion(question);
        if (FUTURE_QUESTION.matcher(normalized).find()) return new Facts(null, null, Map.of());
        if (UNSUPPORTED_SCOPE.matcher(normalized).find()) return new Facts(null, null, Map.of());
        var scope = INNINGS.matcher(normalized);
        Integer innings = null;
        if (scope.find()) {
            String label = scope.group("number") != null ? scope.group("number") : scope.group("ordinal");
            innings = switch (label) {
                case "first", "1st", "1", "pehli", "pahli" -> 1;
                case "second", "2nd", "2", "dusri", "doosri" -> 2;
                default -> null;
            };
            if (scope.find()) return new Facts(null, null, Map.of());
            normalized = scope.replaceFirst(" ").replaceAll("\\s+", " ").replaceFirst("^\\s*,", "").trim();
        }
        var fields = new LinkedHashSet<String>();
        boolean summaryQuestion = MATCH_SUMMARY.matcher(normalized).find() || normalized.contains("dominant");
        if (summaryQuestion) {
            fields.addAll(java.util.List.of("TOP_SCORER", "RUNS", "WICKETS", "OVERS", "RUN_RATE"));
        } else {
            for (String part : normalized.split("\\s*(?:,\\s*(?:and\\s+)?|\\band\\b)\\s*", -1)) {
                String topic = QUESTION_END.matcher(QUESTION_START.matcher(part).replaceFirst("")).replaceFirst("");
                String field = fieldFor(topic);
                if (field == null) return new Facts(null, null, Map.of());
                fields.add(field);
            }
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
        if (fields.contains("TARGET") && score.target() != null) facts.put("TARGET", String.valueOf(score.target()));
        if (fields.contains("RUNS_NEEDED") && score.target() != null)
            facts.put("RUNS_NEEDED", String.valueOf(Math.max(0, score.target() - score.runs())));
        if (fields.contains("BALLS_REMAINING")) facts.put("BALLS_REMAINING", String.valueOf(Math.max(0, 120 - score.legalBalls())));
        if (fields.contains("REQUIRED_RATE") && score.target() != null) {
            int remaining = Math.max(0, 120 - score.legalBalls());
            facts.put("REQUIRED_RATE", remaining == 0 ? "unavailable with no balls remaining"
                    : String.format(Locale.ROOT, "%.2f", Math.max(0, score.target() - score.runs()) * 600.0 / remaining));
        }
        return new Facts(ball.getCycleNumber(), ball.getInnings(), facts);
    }

    /** A compact, database-backed context for open-ended match questions. */
    @Transactional(readOnly = true)
    public Facts context(UUID matchId) {
        var latest = balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId).orElse(null);
        if (latest == null) return new Facts(0, 0, Map.of());
        var deliveries = balls.findByMatchIdAndCycleNumberAndSequenceNumberLessThanEqualOrderBySequenceNumberAsc(
                matchId, latest.getCycleNumber(), latest.getSequenceNumber());
        if (deliveries.isEmpty()) return new Facts(0, 0, Map.of());
        ScorecardDto card = ScorecardCalculator.calculate(latest.getCycleNumber(), latest.getSequenceNumber(), deliveries);
        var facts = new LinkedHashMap<String, String>();
        facts.put("CYCLE", String.valueOf(latest.getCycleNumber()));
        facts.put("CURRENT_INNINGS", String.valueOf(latest.getInnings()));
        matches.findById(matchId).ifPresent(match -> {
            facts.put("MATCH", match.getTitle());
            facts.put("HOME_TEAM", match.getHomeTeam());
            facts.put("AWAY_TEAM", match.getAwayTeam());
            if (match.getVenue() != null && !match.getVenue().isBlank()) facts.put("VENUE", match.getVenue());
            facts.put("FORMAT", match.getFormat().name());
            facts.put("MATCH_STATUS", match.getStatus().name());
            if (match.getResultSummary() != null && !match.getResultSummary().isBlank())
                facts.put("MATCH_RESULT", match.getResultSummary());
        });
        for (ScorecardDto.Innings inning : card.innings()) addInningsFacts(facts, inning);
        ScorecardDto.Innings current = card.innings().stream().filter(i -> i.number() == latest.getInnings())
                .findFirst().orElse(null);
        if (current != null) {
            facts.put("CURRENT_SCORE", current.runs() + "/" + current.wickets());
            facts.put("CURRENT_OVERS", current.overs());
            facts.put("CURRENT_RUN_RATE", String.format(Locale.ROOT, "%.2f", current.runRate()));
            if (current.target() != null) {
                facts.put("TARGET", String.valueOf(current.target()));
                facts.put("RUNS_NEEDED", String.valueOf(Math.max(0, current.target() - current.runs())));
                facts.put("REQUIRED_RATE", current.requiredRate() == null ? "unavailable" : String.format(Locale.ROOT, "%.2f", current.requiredRate()));
                facts.put("BALLS_REMAINING", String.valueOf(Math.max(0, 120 - current.legalBalls())));
            }
        }
        var last = deliveries.getLast();
        facts.put("LAST_DELIVERY", last.getOverNumber() + "." + last.getBallNumber() + ": "
                + last.getBowlerName() + " to " + last.getBatsmanName() + ", "
                + (last.getIsWicket() ? "wicket" : (last.getRuns() + " batter runs"))
                + (last.getExtras() > 0 ? ", " + last.getExtras() + " " + last.getExtraType() + " extra" : ""));
        Long lastOverRuns = balls.sumOverRuns(matchId, latest.getCycleNumber(), latest.getInnings(), latest.getOverNumber());
        facts.put("LAST_OVER_RUNS", String.valueOf(lastOverRuns == null ? 0 : lastOverRuns));
        facts.put("LAST_OVER", String.valueOf(latest.getOverNumber()));
        var next = ScoreState.beforeNext(latest);
        var batting = roster.players(matchId, next.innings() == 1 ? "HOME" : "AWAY");
        var bowling = roster.players(matchId, next.innings() == 1 ? "AWAY" : "HOME");
        if (batting.size() >= 11 && !bowling.isEmpty()) {
            try {
                var pair = com.krickbuzz.live.engine.PlayerRotation.next(latest, next, batting);
                facts.put("CURRENT_STRIKER", pair.striker());
                facts.put("CURRENT_NON_STRIKER", pair.nonStriker());
                facts.put("CURRENT_BOWLER", com.krickbuzz.live.engine.PlayerRotation.bowler(next.nextOver(), bowling));
            } catch (IllegalStateException ignored) { /* roster may be incomplete; do not guess */ }
        }
        return new Facts(latest.getCycleNumber(), latest.getInnings(), facts);
    }

    public String fallbackAnswer(String question, Facts context) {
        String q = normalizeQuestion(question);
        Map<String, String> values = context.values();
        String currentPrefix = "INNINGS_" + context.innings() + "_";
        if (q.matches(".*\\b(top scorer|highest scorer|leading scorer|most runs|best batter)\\b.*"))
            return values.getOrDefault(currentPrefix + "TOP_SCORER", NO_DATA);
        if (q.matches(".*\\b(top bowler|most wickets|wicket taker|wicket-taker|who took wickets)\\b.*"))
            return values.getOrDefault(currentPrefix + "TOP_BOWLER", NO_DATA);
        for (var entry : values.entrySet()) {
            if (!entry.getKey().matches("INNINGS_\\d+_(BATTER|BOWLER)_\\d+")) continue;
            String recorded = entry.getValue();
            String player = recorded.split(" ", 2)[0].toLowerCase(Locale.ROOT);
            if (player.length() > 2 && q.contains(player)
                    && q.matches(".*\\b(runs?|score|balls?|fours?|sixes|wickets?|economy|figures)\\b.*"))
                return recorded + ".";
        }
        if (MATCH_SUMMARY.matcher(q).find() || q.contains("dominant") || q.contains("situation")) {
            return "Cycle " + values.getOrDefault("CYCLE", "?") + ", innings " + values.getOrDefault("CURRENT_INNINGS", "?")
                    + " — score " + values.getOrDefault("CURRENT_SCORE", "not recorded")
                    + " in " + values.getOrDefault("CURRENT_OVERS", "not recorded") + " overs, run rate "
                    + values.getOrDefault("CURRENT_RUN_RATE", "not recorded") + ".";
        }
        if (q.matches(".*\\b(striker|non striker|batting|batter|batsman)\\b.*")) {
            if (values.containsKey("CURRENT_STRIKER")) return "At the crease: " + values.get("CURRENT_STRIKER")
                    + " on strike and " + values.get("CURRENT_NON_STRIKER") + " at the other end.";
            return playerList(values, "BATTER");
        }
        if (q.matches(".*\\b(bowler|bowling|wicket taker|wicket-taker)\\b.*")) {
            if (values.containsKey("CURRENT_BOWLER")) return "The next listed bowler is " + values.get("CURRENT_BOWLER") + ".";
            return playerList(values, "BOWLER");
        }
        if (q.matches(".*\\b(last ball|last delivery|previous ball|previous delivery)\\b.*"))
            return values.containsKey("LAST_DELIVERY") ? "Last recorded delivery: " + values.get("LAST_DELIVERY") + "." : noData();
        if (q.matches(".*\\b(last over|previous over)\\b.*"))
            return values.containsKey("LAST_OVER_RUNS") ? "Over " + values.get("LAST_OVER") + " has " + values.get("LAST_OVER_RUNS") + " recorded runs so far." : noData();
        if (q.matches(".*\\b(target|needed|required|chase)\\b.*")) {
            if (!values.containsKey("TARGET")) return "No chase target is recorded for the current innings.";
            return "Target " + values.get("TARGET") + "; " + values.get("RUNS_NEEDED") + " runs needed in "
                    + values.get("BALLS_REMAINING") + " balls, required rate " + values.get("REQUIRED_RATE") + ".";
        }
        if (q.matches(".*\\b(four|fours|boundary|boundaries|six|sixes|extra|extras)\\b.*")) {
            var keys = values.entrySet().stream().filter(e -> e.getKey().startsWith("INNINGS_" + context.innings() + "_"))
                    .filter(e -> e.getKey().contains("FOUR") || e.getKey().contains("SIX") || e.getKey().contains("EXTRA"))
                    .toList();
            if (!keys.isEmpty()) return "Recorded current-innings breakdown: " + keys.stream()
                    .map(e -> e.getKey().substring(e.getKey().lastIndexOf('_') + 1).toLowerCase(Locale.ROOT) + " " + e.getValue())
                    .collect(java.util.stream.Collectors.joining(", ")) + ".";
        }
        if (q.matches(".*\\b(venue|ground|stadium|where)\\b.*"))
            return values.containsKey("VENUE") ? "The recorded venue is " + values.get("VENUE") + "." : noData();
        if (q.matches(".*\\b(team|teams|playing|playing against|opponent)\\b.*")
                && values.containsKey("HOME_TEAM") && values.containsKey("AWAY_TEAM"))
            return "Recorded teams: " + values.get("HOME_TEAM") + " and " + values.get("AWAY_TEAM") + ".";
        if (q.matches(".*\\b(result|winner|won|match status)\\b.*"))
            return values.getOrDefault("MATCH_RESULT", values.getOrDefault("MATCH_STATUS", noData()));
        return NO_DATA;
    }

    private String playerList(Map<String, String> values, String kind) {
        var players = values.entrySet().stream().filter(e -> e.getKey().matches("INNINGS_\\d+_" + kind + "_\\d+"))
                .map(Map.Entry::getValue).toList();
        return players.isEmpty() ? noData() : (kind.equals("BATTER") ? "Recorded batting figures: " : "Recorded bowling figures: ")
                + String.join("; ", players) + ".";
    }

    private void addInningsFacts(Map<String, String> facts, ScorecardDto.Innings inning) {
        String prefix = "INNINGS_" + inning.number() + "_";
        facts.put(prefix + "SCORE", inning.runs() + "/" + inning.wickets());
        facts.put(prefix + "RUNS", String.valueOf(inning.runs()));
        facts.put(prefix + "WICKETS", String.valueOf(inning.wickets()));
        facts.put(prefix + "OVERS", inning.overs());
        facts.put(prefix + "RUN_RATE", String.format(Locale.ROOT, "%.2f", inning.runRate()));
        facts.put(prefix + "FOURS", String.valueOf(inning.runMix().fours() / 4));
        facts.put(prefix + "SIXES", String.valueOf(inning.runMix().sixes() / 6));
        facts.put(prefix + "EXTRAS", String.valueOf(inning.runMix().extras()));
        if (inning.target() != null) facts.put(prefix + "TARGET", String.valueOf(inning.target()));
        for (int i = 0; i < inning.batters().size(); i++) {
            var batter = inning.batters().get(i);
            facts.put(prefix + "BATTER_" + (i + 1), batter.name() + " " + batter.runs() + " runs off " + batter.balls()
                    + " balls, " + batter.fours() + " fours and " + batter.sixes() + " sixes" + (batter.dismissal() == null ? ", not out" : ", out " + batter.dismissal()));
        }
        inning.batters().stream().mapToInt(ScorecardDto.Batter::runs).max().ifPresent(highest ->
                facts.put(prefix + "TOP_SCORER", inning.batters().stream().filter(b -> b.runs() == highest)
                        .map(b -> b.name() + " (" + b.runs() + " runs)")
                        .collect(java.util.stream.Collectors.joining(" and "))));
        for (int i = 0; i < inning.bowlers().size(); i++) {
            var bowler = inning.bowlers().get(i);
            facts.put(prefix + "BOWLER_" + (i + 1), bowler.name() + " " + bowler.overs() + " overs, " + bowler.runs()
                    + " runs and " + bowler.wickets() + " wickets");
        }
        inning.bowlers().stream().mapToInt(ScorecardDto.Bowler::wickets).max().stream().filter(highest -> highest > 0).forEach(highest ->
                facts.put(prefix + "TOP_BOWLER", inning.bowlers().stream().filter(b -> b.wickets() == highest)
                        .map(b -> b.name() + " (" + b.wickets() + " wickets)")
                        .collect(java.util.stream.Collectors.joining(" and "))));
    }

    private String noData() { return NO_DATA; }

    public record Facts(Integer cycle, Integer innings, Map<String, String> values) {}

    public boolean explicitlyOutOfScope(String question) {
        String normalized = normalizeQuestion(question);
        return FUTURE_QUESTION.matcher(normalized).find() || UNSUPPORTED_SCOPE.matcher(normalized).find();
    }

    private String fieldFor(String topic) {
        if (topic.isBlank()) return null;
        if (topic.matches(".*\\b(required run rate|required rate|chase rate)\\b.*")) return "REQUIRED_RATE";
        if (topic.matches(".*\\b(target|target score)\\b.*")) return "TARGET";
        if (topic.matches(".*\\b(runs needed|needed to win|need to win|remaining runs|to win)\\b.*")
                || topic.matches(".*\\b(need|needed)\\b.*\\bruns?\\b.*")) return "RUNS_NEEDED";
        if (topic.matches(".*\\b(balls remaining|balls left|deliveries remaining)\\b.*")) return "BALLS_REMAINING";
        if (topic.matches(".*\\b(run rate|run-rate|runrate|scoring rate|scoring pace|runs per over|rr)\\b.*")) return "RUN_RATE";
        if (topic.matches(".*\\b(top scorer|highest scorer|leading scorer|leading batter|best batter|most runs|scored most|scoring most)\\b.*")
                || topic.matches(".*\\b(highest|most|maximum|leading|top)\\b.*\\b(runs?|bat|batter|batsman|scorer)\\b.*")) return "TOP_SCORER";
        if (topic.matches(".*\\b(wickets?|dismissals?|outs?)\\b.*")) return "WICKETS";
        if (topic.matches(".*\\b(overs?|legal balls?)\\b.*")) return topic.contains("ball") ? "LEGAL_BALLS" : "OVERS";
        if (topic.matches(".*\\b(runs?|score|scored)\\b.*")) return "RUNS";
        return null;
    }

    private String normalizeQuestion(String question) {
        String normalized = question.strip().toLowerCase(Locale.ROOT).replace('’', '\'')
                .replaceAll("\\s+", " ").replaceFirst("[?.!]+$", "");
        normalized = normalized.replaceAll("\\bsabse\\s+(?:jyada|zyada|adhik)\\s+runs?\\s+(?:kisne\\s+)?(?:banaye|banaya)\\b", "top scorer");
        return normalized
                .replace("पहली पारी", "first innings").replace("पहली innings", "first innings")
                .replace("दूसरी पारी", "second innings").replace("दूसरी innings", "second innings")
                .replace("सबसे ज्यादा रन", "top scorer").replace("सबसे ज़्यादा रन", "top scorer")
                .replace("सबसे अधिक रन", "top scorer").replace("किसने सबसे ज्यादा रन बनाए", "top scorer")
                .replace("टॉप स्कोरर", "top scorer").replace("टॉप स्कोर", "top scorer")
                .replace("कौन बल्लेबाजी", "who is batting").replace("कौन बॉलिंग", "who is bowling")
                .replace("लक्ष्य", "target").replace("कितने चाहिए", "runs needed")
                .replace("रन रेट", "run rate").replace("रनरेट", "run rate")
                .replace("रन", "runs").replace("विकेट", "wickets").replace("ओवर", "overs")
                .replace("कितने रन", "runs").replace("कितने विकेट", "wickets")
                .replace("स्कोर", "score").replace("कितना", " ").replace("कितने", " ")
                .replace("कितनी", " ").replace("क्या", " ").replace("कौन", " ")
                .replace("है", " ").replace("हैं", " ").replace("गिरे", " ").replace("हुए", " ")
                .replace("बनाए", " ").replace("बने", " ").replace("में", " ").replace("बताओ", " ").replace("बताइए", " ")
                .replaceAll("\\b(please|mujhe|abhi|batao|btao|kaun|kisne|kitna|kitne|kitni|kya|hai|hain|hua|hue|gire|bane|banaye|me|mein|ka|ki|ke|ne|chal|raha|rha|right|now|currently)\\b", " ")
                .replaceAll("\\s+", " ").trim();
    }
}
