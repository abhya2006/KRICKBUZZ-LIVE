package com.krickbuzz.live.stream;

import java.util.UUID;

/** Local wake-up hint after a persisted chat message commits. */
public record ChatMessageSignal(UUID matchId) { }
