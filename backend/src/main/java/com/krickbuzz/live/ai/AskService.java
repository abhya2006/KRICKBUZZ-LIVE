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
        if (verified.values().isEmpty()) return "I can only answer from recorded match data. Ask for a top scorer, runs, wickets, overs or run rate in the current, first or second innings of this cycle.";
        if (!gemini.configured() || gemini.rateLimited()) {
            log.debug("Ask the Match AI provider is unavailable; returning verified scoreboard facts");
            return scoreboardAnswer(verified);
        }
        try {
            var templates = gemini.templates("For each JSON field, write a short natural cricket answer about that field. " +
                    "Use the placeholder {VALUE} exactly once in each field. Use only simple connective words and " +
                    "the field's cricket label. Never write numbers, names or additional facts outside the placeholder.", verified.values());
            String lines = verified.values().entrySet().stream().map(entry -> FactTemplate.renderStatistic(
                    templates.get(entry.getKey()), entry.getKey(), entry.getValue())).collect(Collectors.joining(" "));
            return "Cycle " + verified.cycle() + ", innings " + verified.innings() + ": " + lines;
        } catch (GeminiException ex) {
            log.warn("Ask the Match AI provider failed; returning verified scoreboard facts: {}", ex.getMessage());
            return scoreboardAnswer(verified);
        }
    }

    private String scoreboardAnswer(MatchFactsService.Facts verified) {
        return "Scoreboard data · Cycle " + verified.cycle() + ", innings " + verified.innings() + ": "
                + verified.values().entrySet().stream().map(e -> e.getKey().replace('_', ' ') + ": " + e.getValue())
                .collect(Collectors.joining(" · ")) + ". AI wording is currently unavailable.";
    }
}
