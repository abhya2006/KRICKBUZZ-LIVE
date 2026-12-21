package com.krickbuzz.live.dto;

import java.util.UUID;

public record LeaderboardEntry(int rank, UUID userId, String name, long points, long correctPredictions) {}
