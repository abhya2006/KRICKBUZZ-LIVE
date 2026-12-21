package com.krickbuzz.live.dto;

import com.krickbuzz.live.entity.Prediction;
import com.krickbuzz.live.entity.PredictionStatus;
import com.krickbuzz.live.entity.PredictionType;

import java.time.Instant;
import java.util.UUID;

public record PredictionDto(
        UUID id,
        UUID userId,
        UUID matchId,
        UUID ballId,
        PredictionType type,
        String predictionValue,
        PredictionStatus status,
        Integer pointsAwarded,
        Instant resolvedAt,
        Instant createdAt
) {
    public static PredictionDto from(Prediction prediction) {
        return new PredictionDto(
                prediction.getId(),
                prediction.getUser().getId(),
                prediction.getMatch().getId(),
                prediction.getBall() != null ? prediction.getBall().getId() : null,
                prediction.getType(),
                prediction.getPredictionValue(),
                prediction.getStatus(),
                prediction.getPointsAwarded(),
                prediction.getResolvedAt(),
                prediction.getCreatedAt()
        );
    }
}
