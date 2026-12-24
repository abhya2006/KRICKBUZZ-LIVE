package com.krickbuzz.live.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeliveryDto(long sequence, String matchId, int cycle, int innings,
        int overNumber, int ballNumber, boolean legal, int runs, int extras, ExtraType extraType,
        boolean wicket, DismissalType dismissalType, String batsmanName, String bowlerName,
        String commentary, int inningsRuns, int inningsWickets, int legalBalls,
        String overs, double runRate, Integer target, Instant createdAt) {
    @JsonProperty("type")
    public String type() { return "ball"; }

    @JsonProperty("seq")
    public long seq() { return sequence; }

    public static DeliveryDto from(Ball ball, String matchId) {
        ScoreState score = new ScoreState(ball.getCycleNumber(), ball.getInnings(),
                ball.getInningsRuns(), ball.getInningsWickets(), ball.getLegalBalls(), ball.getTargetRuns());
        return new DeliveryDto(ball.getSequenceNumber(), matchId, score.cycle(), score.innings(),
                ball.getOverNumber(), ball.getBallNumber(), ball.getLegal(), ball.getRuns(), ball.getExtras(),
                ball.getExtraType(), ball.getIsWicket(), ball.getDismissalType(), ball.getBatsmanName(),
                ball.getBowlerName(), ball.getCommentary(), score.runs(), score.wickets(), score.legalBalls(),
                score.overs(), score.runRate(), score.target(), ball.getCreatedAt());
    }
}
