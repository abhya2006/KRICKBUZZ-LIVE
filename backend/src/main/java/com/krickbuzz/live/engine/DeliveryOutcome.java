package com.krickbuzz.live.engine;

import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;

public record DeliveryOutcome(int runs, int extras, ExtraType extraType, DismissalType dismissal) {
    public DeliveryOutcome {
        if (runs < 0 || extras < 0 || (extraType == null && extras != 0)
                || ((extraType == ExtraType.WIDE || extraType == ExtraType.NO_BALL) && extras < 1)
                || (extraType == ExtraType.WIDE && runs != 0)
                || (dismissal != null && (extraType == ExtraType.WIDE || extraType == ExtraType.NO_BALL))) {
            throw new IllegalArgumentException("Invalid delivery outcome");
        }
    }

    public boolean legal() {
        return extraType != ExtraType.WIDE && extraType != ExtraType.NO_BALL;
    }

    public boolean wicket() {
        return dismissal != null;
    }
}
