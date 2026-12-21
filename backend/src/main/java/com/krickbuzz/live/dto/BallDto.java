package com.krickbuzz.live.dto;

import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;

import java.util.UUID;

public record BallDto(
        UUID id,
        UUID matchId,
        Integer innings,
        Integer overNumber,
        Integer ballNumber,
        String batsmanName,
        String bowlerName,
        Integer runs,
        Integer extras,
        ExtraType extraType,
        Boolean isWicket,
        DismissalType dismissalType,
        String dismissedPlayer,
        String commentary
) {
    public static BallDto from(Ball ball) {
        return new BallDto(
                ball.getId(),
                ball.getMatch().getId(),
                ball.getInnings(),
                ball.getOverNumber(),
                ball.getBallNumber(),
                ball.getBatsmanName(),
                ball.getBowlerName(),
                ball.getRuns(),
                ball.getExtras(),
                ball.getExtraType(),
                ball.getIsWicket(),
                ball.getDismissalType(),
                ball.getDismissedPlayer(),
                ball.getCommentary()
        );
    }
}
