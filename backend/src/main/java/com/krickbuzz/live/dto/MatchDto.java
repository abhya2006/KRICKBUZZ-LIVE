package com.krickbuzz.live.dto;

import com.krickbuzz.live.entity.Match;
import com.krickbuzz.live.entity.MatchFormat;
import com.krickbuzz.live.entity.MatchStatus;

import java.time.Instant;

public record MatchDto(
        String id,
        String title,
        String homeTeam,
        String awayTeam,
        String venue,
        MatchFormat format,
        MatchStatus status,
        Instant scheduledAt,
        Instant startedAt,
        Instant endedAt,
        String tossDetails,
        String resultSummary
) {
    public static MatchDto from(Match match) {
        return new MatchDto(
                match.getPublicId() != null ? match.getPublicId() : match.getId().toString(),
                match.getTitle(),
                match.getHomeTeam(),
                match.getAwayTeam(),
                match.getVenue(),
                match.getFormat(),
                match.getStatus(),
                match.getScheduledAt(),
                match.getStartedAt(),
                match.getEndedAt(),
                match.getTossDetails(),
                match.getResultSummary()
        );
    }
}
