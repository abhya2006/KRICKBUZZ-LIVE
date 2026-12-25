package com.krickbuzz.live.ai;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Only model-written connective text and server-owned fact placeholders may be returned. */
public final class FactTemplate {
    private static final Pattern SLOT = Pattern.compile("\\{([A-Z][A-Z0-9_]*)\\}");
    private static final Set<String> WORDS = Set.of("a", "an", "the", "to", "for", "and", "is", "are", "has", "have",
            "on", "with", "at", "from", "as", "now", "score", "stands", "moves", "takes", "bowls", "delivers", "against",
            "of", "runs", "wickets", "overs", "legal", "balls", "bowled", "rate", "current", "innings", "top", "scorer", "leading", "batter", "leader", "faces",
            "leads", "so", "far", "total", "per", "there", "were", "was", "recorded", "run", "in", "this", "over", "by",
            "currently", "batting", "bowling", "striker", "non", "partnership", "required", "target", "chase",
            "remaining", "needs", "need", "wicket", "fall", "fell", "four", "fours", "six", "sixes", "extras",
            "last", "delivery", "ball", "team", "teams", "venue", "result", "status", "figures", "highest",
            "most", "not", "out", "listed", "home", "away", "breakdown",
            "more", "than", "less", "won", "lost", "tied", "yet", "enough", "information", "answer", "available");
    private FactTemplate() {}

    public static String renderStatistic(String template, String field, String value) {
        Set<String> labels = switch (field) {
            case "TOP_SCORER" -> Set.of("top", "scorer", "leading", "batter", "leader", "leads");
            case "RUNS" -> Set.of("runs", "run", "score", "total");
            case "WICKETS" -> Set.of("wickets", "total");
            case "OVERS" -> Set.of("overs", "over", "total");
            case "LEGAL_BALLS" -> Set.of("legal", "balls", "bowled", "total");
            case "RUN_RATE" -> Set.of("run", "rate", "per", "over");
            case "SCORE" -> Set.of("score", "total", "runs", "wickets", "overs", "over");
            case "TOP_BATTER" -> Set.of("top", "scorer", "leading", "batter", "leader", "leads");
            case "TOP_OVER" -> Set.of("over", "runs", "total");
            default -> throw new GeminiException(true, "Unknown statistic");
        };
        String prose = SLOT.matcher(template == null ? "" : template).replaceAll("");
        Set<String> connective = Set.of("a", "an", "the", "is", "are", "has", "have", "on", "with", "at", "of",
                "in", "this", "current", "innings", "now", "stands", "so", "far", "recorded", "were", "was");
        var words = Pattern.compile("[A-Za-z]+").matcher(prose);
        while (words.find()) {
            String word = words.group().toLowerCase(java.util.Locale.ROOT);
            if (!labels.contains(word) && !connective.contains(word)) throw new GeminiException(true, "Mismatched statistic label");
        }
        return render(template, Map.of("VALUE", value));
    }

    public static String render(String template, Map<String, String> facts) {
        if (template == null || template.length() > 250 || template.contains("\n") || template.contains("\r"))
            throw new GeminiException(true, "Invalid generated text");
        var matcher = SLOT.matcher(template);
        Set<String> seen = new HashSet<>();
        while (matcher.find()) {
            if (!facts.containsKey(matcher.group(1)) || !seen.add(matcher.group(1)))
                throw new GeminiException(true, "Invalid generated facts");
        }
        if (!seen.equals(facts.keySet())) throw new GeminiException(true, "Generated text omitted facts");
        String prose = SLOT.matcher(template).replaceAll("");
        if (!prose.matches("[A-Za-z\\s.,:;!—–-]*")) throw new GeminiException(true, "Invalid generated text");
        var words = Pattern.compile("[A-Za-z]+").matcher(prose);
        while (words.find()) if (!WORDS.contains(words.group().toLowerCase(java.util.Locale.ROOT)))
            throw new GeminiException(true, "Unverified generated text");
        String result = template;
        for (var fact : facts.entrySet()) result = result.replace("{" + fact.getKey() + "}", fact.getValue());
        return result;
    }

    /** Render a model answer only when every factual token is an exact server supplied value. */
    public static String renderGroundedAnswer(String template, Map<String, String> facts) {
        if (template == null || template.isBlank() || template.length() > 500
                || template.contains("\n") || template.contains("\r"))
            throw new GeminiException(true, "Invalid generated answer");
        var matcher = SLOT.matcher(template);
        Set<String> seen = new HashSet<>();
        while (matcher.find()) {
            String key = matcher.group(1);
            if (!facts.containsKey(key) || key.equals("USER_QUESTION") || !seen.add(key))
                throw new GeminiException(true, "Generated answer referenced an unverified fact");
        }
        if (seen.isEmpty()) throw new GeminiException(true, "Generated answer omitted verified facts");
        String prose = SLOT.matcher(template).replaceAll("");
        if (!prose.matches("[A-Za-z\\s.,:;!—–?-]*"))
            throw new GeminiException(true, "Generated answer contains unverified characters");
        var words = Pattern.compile("[A-Za-z]+").matcher(prose);
        while (words.find()) if (!WORDS.contains(words.group().toLowerCase(java.util.Locale.ROOT)))
            throw new GeminiException(true, "Generated answer contains unverified wording");
        String result = template;
        for (String key : seen) result = result.replace("{" + key + "}", facts.get(key));
        if (result.contains("{")) throw new GeminiException(true, "Generated answer contains an unresolved fact");
        return result;
    }
}
