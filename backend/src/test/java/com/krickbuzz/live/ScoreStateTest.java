package com.krickbuzz.live;

import com.krickbuzz.live.engine.DeliveryOutcome;
import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScoreStateTest {
    @Test
    void extrasAddRunsWithoutConsumingLegalBalls() {
        ScoreState score = new ScoreState(1, 1, 0, 0, 0, null)
                .apply(new DeliveryOutcome(0, 1, ExtraType.WIDE, null))
                .apply(new DeliveryOutcome(2, 1, ExtraType.NO_BALL, null))
                .apply(new DeliveryOutcome(4, 0, null, null))
                .apply(new DeliveryOutcome(0, 0, null, DismissalType.CAUGHT));
        assertEquals(8, score.runs());
        assertEquals(1, score.wickets());
        assertEquals(2, score.legalBalls());
        assertEquals("0.2", score.overs());
        assertEquals(24.0, score.runRate());
    }

    @Test
    void oversUseSixLegalBalls() {
        ScoreState score = new ScoreState(1, 1, 12, 0, 5, null)
                .apply(new DeliveryOutcome(1, 0, null, null));
        assertEquals("1.0", score.overs());
        assertEquals(2, score.nextOver());
        assertEquals(1, score.nextBall());
        assertEquals(13.0, score.runRate());
        assertEquals(0.0, new ScoreState(1, 1, 1, 0, 0, null).runRate());
    }

    @Test
    void inningsAndCyclesAdvanceAtTheirBoundaries() {
        Ball last = new Ball();
        last.setCycleNumber(2);
        last.setInnings(1);
        last.setInningsRuns(150);
        last.setInningsWickets(10);
        last.setLegalBalls(110);
        ScoreState chase = ScoreState.beforeNext(last);
        assertEquals(new ScoreState(2, 2, 0, 0, 0, 151), chase);
        last.setInnings(2);
        last.setTargetRuns(151);
        last.setInningsRuns(151);
        last.setInningsWickets(3);
        assertEquals(new ScoreState(3, 1, 0, 0, 0, null), ScoreState.beforeNext(last));
        last.setInningsRuns(100);
        last.setLegalBalls(120);
        assertEquals(3, ScoreState.beforeNext(last).cycle());
    }
}
