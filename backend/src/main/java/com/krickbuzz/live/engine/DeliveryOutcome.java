package com.krickbuzz.live.engine;

import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;

public record DeliveryOutcome(int runs, int extras, ExtraType extraType, DismissalType dismissal) {
    public DeliveryOutcome {
        if (runs < 0 || extras < 0 || (extraType == null && extras != 0)
                || ((extraType == ExtraType.WIDE || extraType == ExtraType.NO_BALL) && extras < 1)
                || (extraType == ExtraType.WIDE && runs != 0)
                || ((extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE) && runs != 0)
                || (extraType == ExtraType.WIDE && dismissal != null
                    && dismissal != DismissalType.RUN_OUT && dismissal != DismissalType.STUMPED)
                || (extraType == ExtraType.NO_BALL && dismissal != null && dismissal != DismissalType.RUN_OUT)) {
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

