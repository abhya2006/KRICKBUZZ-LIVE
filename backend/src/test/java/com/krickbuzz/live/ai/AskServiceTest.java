package com.krickbuzz.live.ai;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AskServiceTest {
    private final MatchFactsService facts = mock(MatchFactsService.class);
    private final GeminiClient gemini = mock(GeminiClient.class);
    private final AskService service = new AskService(facts, gemini);
    private final UUID matchId = UUID.randomUUID();

    @Test
    void unavailableAiReturnsCleanAnswerFromVerifiedFacts() {
        when(facts.verified(matchId, "What is the score?"))
                .thenReturn(new MatchFactsService.Facts(91, 2, Map.of("RUNS", "133", "WICKETS", "4")));
        when(gemini.configured()).thenReturn(false);

        String answer = service.answer(matchId, "What is the score?");

        assertTrue(answer.startsWith("Cycle 91, innings 2 — "));
        assertTrue(answer.contains("RUNS: 133"));
        assertTrue(answer.contains("WICKETS: 4"));
        assertTrue(answer.endsWith("."));
        assertFalse(answer.toLowerCase().contains("unavailable"));
        assertFalse(answer.toLowerCase().contains("rate limit"));
    }
}
