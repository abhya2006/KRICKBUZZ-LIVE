package com.krickbuzz.live.engine;

import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class BallGenerator {
    public DeliveryOutcome next() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 5) return new DeliveryOutcome(0, 1, ExtraType.WIDE, null);
        if (roll < 8) return new DeliveryOutcome(0, 1, ExtraType.NO_BALL, null);
        if (roll < 12) return new DeliveryOutcome(0, 0, null, DismissalType.CAUGHT);
        int runs = roll < 36 ? 0 : roll < 68 ? 1 : roll < 78 ? 2 : roll < 82 ? 3 : roll < 94 ? 4 : 6;
        return new DeliveryOutcome(runs, 0, null, null);
    }
}
