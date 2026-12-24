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
