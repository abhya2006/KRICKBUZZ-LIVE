package com.krickbuzz.live.ai;

import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AskService {
    private static final Logger log = LoggerFactory.getLogger(AskService.class);
    private final MatchFactsService facts;
    private final GeminiClient gemini;
    public AskService(MatchFactsService facts, GeminiClient gemini) { this.facts = facts; this.gemini = gemini; }

    public String answer(UUID matchId, String question) {
        var verified = facts.verified(matchId, question);
        if (Integer.valueOf(0).equals(verified.cycle())) return "No deliveries are available for this match yet.";
        if (facts.explicitlyOutOfScope(question)) return "The recorded match data does not include enough information to answer that yet.";
        var context = facts.context(matchId);
        if (Integer.valueOf(0).equals(context.cycle())) return "No deliveries are available for this match yet.";
        if (context.values().isEmpty()) return "The recorded match data does not include enough information to answer that yet.";
        if (!gemini.configured() || gemini.rateLimited()) {
            log.debug("Ask the Match AI provider is unavailable; returning verified scoreboard facts");
            return fallback(question, verified, context);
        }
        try {
            return gemini.answerQuestion(question, context.values());
        } catch (GeminiException ex) {
            log.warn("Ask the Match AI provider failed; returning verified match facts: {}", ex.getMessage());
            return fallback(question, verified, context);
        }
    }

    private String fallback(String question, MatchFactsService.Facts verified, MatchFactsService.Facts context) {
        String answer = facts.fallbackAnswer(question, context);
        return (answer == null || MatchFactsService.NO_DATA.equals(answer)) && !verified.values().isEmpty()
                ? scoreboardAnswer(verified) : answer;
    }

    private String scoreboardAnswer(MatchFactsService.Facts verified) {
        return "Cycle " + verified.cycle() + ", innings " + verified.innings() + " — "
                + verified.values().entrySet().stream().map(e -> e.getKey().replace('_', ' ') + ": " + e.getValue())
                .collect(Collectors.joining(" · ")) + ".";
    }
}
