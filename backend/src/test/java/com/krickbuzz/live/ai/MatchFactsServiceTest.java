package com.krickbuzz.live.ai;

import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.repository.BallRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MatchFactsServiceTest {
    private final UUID matchId = UUID.randomUUID();
    private final BallRepository balls = mock(BallRepository.class);
    private final MatchFactsService service = new MatchFactsService(balls);

    @Test
    void readsTheRequestedInningsWithinTheCurrentCycle() {
        var chase = ball(2, 45, 118);
        when(balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId)).thenReturn(Optional.of(chase));
        when(balls.findTopByMatchIdAndCycleNumberAndInningsAndSequenceNumberLessThanEqualOrderBySequenceNumberDesc(
                matchId, 7, 1, 118L)).thenReturn(Optional.of(ball(1, 132, 95)));

        var facts = service.verified(matchId, "How many runs were scored in innings 1?");
        assertEquals(7, facts.cycle());
        assertEquals(1, facts.innings());
        assertEquals(Map.of("RUNS", "132"), facts.values());
        assertEquals(Map.of("RUNS", "45"), service.verified(matchId, "What is the second innings score?").values());
        assertEquals(Map.of("RUNS", "45"), service.verified(matchId, "What is the score?").values());
    }

    @Test
    void refusesAnInningsThatHasNotStarted() {
        when(balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId)).thenReturn(Optional.of(ball(1, 42, 90)));
        var facts = service.verified(matchId, "What is the score in innings 2?");
        assertEquals(2, facts.innings());
        assertTrue(facts.values().isEmpty());
    }

    @Test
    void understandsHinglishAndHindiVoiceQuestions() {
        when(balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId)).thenReturn(Optional.of(ball(2, 45, 118)));
        assertEquals(Map.of("RUNS", "45"), service.verified(matchId, "Abhi score kya hai?").values());
        assertEquals(Map.of("WICKETS", "2"), service.verified(matchId, "Kitne wickets gire hain?").values());
        assertEquals(Map.of("OVERS", "4.0"), service.verified(matchId, "दूसरी पारी में कितने ओवर हुए?").values());
        assertEquals(Map.of("RUN_RATE", "11.25"), service.verified(matchId, "रन रेट क्या है?").values());
    }

    @Test
    void understandsVoiceQuestionsAboutTheTopScorer() {
        when(balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId)).thenReturn(Optional.of(ball(2, 45, 118)));
        var batter = mock(BallRepository.BatterRuns.class);
        when(batter.getName()).thenReturn("A. Batter");
        when(batter.getRuns()).thenReturn(32L);
        when(balls.batterRuns(matchId, 7, 2, 118L)).thenReturn(java.util.List.of(batter));
        assertEquals(Map.of("TOP_SCORER", "A. Batter (32 batter runs)"),
                service.verified(matchId, "Sabse zyada run kisne banaye?").values());
        assertEquals(Map.of("TOP_SCORER", "A. Batter (32 batter runs)"),
                service.verified(matchId, "टॉप स्कोरर कौन है?").values());
        assertEquals(Map.of("TOP_SCORER", "A. Batter (32 batter runs)"),
                service.verified(matchId, "Who's leading with the bat?").values());
    }

    @Test
    void understandsParaphrasedMatchQuestionsAndBuildsSummaryFromStoredFacts() {
        when(balls.findTopByMatchIdOrderBySequenceNumberDesc(matchId)).thenReturn(Optional.of(ball(2, 45, 118)));
        var batter = mock(BallRepository.BatterRuns.class);
        when(batter.getName()).thenReturn("A. Batter");
        when(batter.getRuns()).thenReturn(32L);
        when(balls.batterRuns(matchId, 7, 2, 118L)).thenReturn(java.util.List.of(batter));

        assertEquals(Map.of("RUNS", "45"), service.verified(matchId, "How many runs so far?").values());
        assertEquals(Map.of("RUN_RATE", "11.25"), service.verified(matchId, "What's the scoring pace?").values());
        assertEquals(Map.of("TOP_SCORER", "A. Batter (32 batter runs)", "RUNS", "45", "WICKETS", "2",
                        "OVERS", "4.0", "RUN_RATE", "11.25"),
                service.verified(matchId, "Who is currently dominating?").values());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "How many runs will the batting side score tomorrow?",
            "What is the score in cycle 1?",
            "What is India's score?",
            "What is the score in innings 1 and innings 2?",
            "What is the score in innings 3?"
    })
    void refusesUnsupportedQuestionsWithoutReadingCurrentStats(String question) {
        assertTrue(service.verified(matchId, question).values().isEmpty());
        verifyNoInteractions(balls);
    }

    private Ball ball(int innings, int runs, long sequence) {
        Ball ball = new Ball();
        ball.setCycleNumber(7);
        ball.setInnings(innings);
        ball.setSequenceNumber(sequence);
        ball.setInningsRuns(runs);
        ball.setInningsWickets(2);
        ball.setLegalBalls(24);
        return ball;
    }
}
