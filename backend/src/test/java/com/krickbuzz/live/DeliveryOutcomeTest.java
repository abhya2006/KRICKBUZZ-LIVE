package com.krickbuzz.live;

import com.krickbuzz.live.engine.DeliveryOutcome;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeliveryOutcomeTest {
    @Test
    void manualOutcomeClassifiesLegalAndIllegalDeliveries() {
        assertFalse(new DeliveryOutcome(0, 1, ExtraType.WIDE, null).legal());
        assertFalse(new DeliveryOutcome(4, 1, ExtraType.NO_BALL, null).legal());
        assertTrue(new DeliveryOutcome(0, 2, ExtraType.BYE, null).legal());
        assertTrue(new DeliveryOutcome(6, 0, null, null).legal());
    }

    @Test
    void acceptsCricketDismissalsThatCanOccurOnAnIllegalDelivery() {
        assertTrue(new DeliveryOutcome(0, 1, ExtraType.WIDE, DismissalType.STUMPED).wicket());
        assertTrue(new DeliveryOutcome(0, 1, ExtraType.NO_BALL, DismissalType.RUN_OUT).wicket());
        assertThrows(IllegalArgumentException.class,
                () -> new DeliveryOutcome(0, 1, ExtraType.NO_BALL, DismissalType.BOWLED));
    }

    @Test
    void rejectsImpossibleByeAndWideScoring() {
        assertThrows(IllegalArgumentException.class,
                () -> new DeliveryOutcome(1, 0, ExtraType.BYE, null));
        assertThrows(IllegalArgumentException.class,
                () -> new DeliveryOutcome(1, 1, ExtraType.WIDE, null));
    }
}

