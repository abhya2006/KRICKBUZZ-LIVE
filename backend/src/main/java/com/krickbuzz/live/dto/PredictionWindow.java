package com.krickbuzz.live.dto;

import java.time.Instant;

public record PredictionWindow(Over currentLocked, Over upcoming, Instant estimatedCloseAt) {
    public record Over(int cycle, int innings, int over) {}
}
