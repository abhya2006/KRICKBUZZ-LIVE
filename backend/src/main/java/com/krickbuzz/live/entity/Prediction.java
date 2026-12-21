package com.krickbuzz.live.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A fan's prediction about a match or a specific delivery.
 */
@Entity
@Table(name = "predictions")
public class Prediction extends BaseEntity {

    @Column(name = "cycle_number")
    private Integer cycleNumber;
    @Column(name = "innings_number")
    private Integer inningsNumber;
    @Column(name = "over_number")
    private Integer overNumber;

    public Integer getCycleNumber() { return cycleNumber; }
    public void setCycleNumber(Integer value) { cycleNumber = value; }
    public Integer getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(Integer value) { inningsNumber = value; }
    public Integer getOverNumber() { return overNumber; }
    public void setOverNumber(Integer value) { overNumber = value; }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    /** Optional: set when the prediction targets one specific delivery. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ball_id")
    private Ball ball;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private PredictionType type;

    @Column(name = "prediction_value", nullable = false, length = 255)
    private String predictionValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PredictionStatus status = PredictionStatus.PENDING;

    @Column(name = "points_awarded", nullable = false)
    private Integer pointsAwarded = 0;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public Ball getBall() {
        return ball;
    }

    public void setBall(Ball ball) {
        this.ball = ball;
    }

    public PredictionType getType() {
        return type;
    }

    public void setType(PredictionType type) {
        this.type = type;
    }

    public String getPredictionValue() {
        return predictionValue;
    }

    public void setPredictionValue(String predictionValue) {
        this.predictionValue = predictionValue;
    }

    public PredictionStatus getStatus() {
        return status;
    }

    public void setStatus(PredictionStatus status) {
        this.status = status;
    }

    public Integer getPointsAwarded() {
        return pointsAwarded;
    }

    public void setPointsAwarded(Integer pointsAwarded) {
        this.pointsAwarded = pointsAwarded;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}
