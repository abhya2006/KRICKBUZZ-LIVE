package com.krickbuzz.live.ai;

import java.util.Map;

/** Renders only verified delivery facts after Gemini selects a safe commentary style. */
public final class CommentaryTemplate {
    private CommentaryTemplate() {}

    public static String render(String style, Map<String, String> facts) {
        String template = switch (style == null ? "" : style.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "BOWLER_TO_BATTER" -> "{BOWLER} bowls to {BATTER}: {OUTCOME}.";
            case "BATTER_OUTCOME" -> "{BATTER} faces {BOWLER}; {OUTCOME}.";
            case "BOWLER_OUTCOME" -> "{BOWLER} delivers against {BATTER}: {OUTCOME}.";
            default -> throw new GeminiException(true, "Invalid commentary style");
        };
        return FactTemplate.render(template, facts);
    }

    /** Verified-data wording for quota/outage fallback; this is not AI generated. */
    public static String renderFallback(Map<String, String> facts) {
        return FactTemplate.render("{BOWLER} to {BATTER}: {OUTCOME}.", facts);
    }
}
