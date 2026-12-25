package com.krickbuzz.live.ai;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
        when(facts.context(matchId)).thenReturn(new MatchFactsService.Facts(91, 2,
                Map.of("CURRENT_SCORE", "133/4", "CURRENT_OVERS", "14.2", "RUNS", "133", "WICKETS", "4")));
        when(gemini.configured()).thenReturn(false);

        String answer = service.answer(matchId, "What is the score?");

        assertTrue(answer.startsWith("Cycle 91, innings 2 — "));
        assertTrue(answer.contains("RUNS: 133"));
        assertTrue(answer.contains("WICKETS: 4"));
        assertTrue(answer.endsWith("."));
        assertFalse(answer.toLowerCase().contains("unavailable"));
        assertFalse(answer.toLowerCase().contains("rate limit"));
    }

    @Test
    void answersBroaderMatchQuestionsFromRecordedFactsWhenProvidersAreUnavailable() {
        when(facts.verified(matchId, "Who is bowling now?"))
                .thenReturn(new MatchFactsService.Facts(null, null, Map.of()));
        when(facts.context(matchId)).thenReturn(new MatchFactsService.Facts(91, 2,
                Map.of("CURRENT_BOWLER", "Ishaan Patel", "CURRENT_INNINGS", "2", "CYCLE", "91")));
        when(facts.fallbackAnswer("Who is bowling now?", facts.context(matchId)))
                .thenReturn("The next listed bowler is Ishaan Patel.");
        when(gemini.configured()).thenReturn(false);

        String answer = service.answer(matchId, "Who is bowling now?");

        assertEquals("The next listed bowler is Ishaan Patel.", answer);
    }

    @Test
    void usesGroundedAiForOpenEndedQuestionsWhenAProviderIsAvailable() {
        when(facts.verified(matchId, "Why is the chase under pressure?"))
                .thenReturn(new MatchFactsService.Facts(null, null, Map.of()));
        var context = new MatchFactsService.Facts(91, 2, Map.of("CURRENT_SCORE", "133/4", "RUNS_NEEDED", "57"));
        when(facts.context(matchId)).thenReturn(context);
        when(gemini.configured()).thenReturn(true);
        when(gemini.rateLimited()).thenReturn(false);
        when(gemini.answerQuestion("Why is the chase under pressure?", context.values()))
                .thenReturn("The chase has 57 runs needed from the recorded score.");

        assertEquals("The chase has 57 runs needed from the recorded score.",
                service.answer(matchId, "Why is the chase under pressure?"));
    }
}
