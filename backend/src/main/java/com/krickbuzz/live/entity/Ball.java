package com.krickbuzz.live.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A single delivery (ball-by-ball record) belonging to a match.
 */
@Entity
@Table(name = "balls")
public class Ball extends BaseEntity {

    @Column(name = "sequence_number", nullable = false)
    private Long sequenceNumber;
    @Column(name = "cycle_number", nullable = false)
    private Integer cycleNumber;
    @Column(name = "legal", nullable = false)
    private Boolean legal;
    @Column(name = "innings_runs", nullable = false)
    private Integer inningsRuns;
    @Column(name = "innings_wickets", nullable = false)
    private Integer inningsWickets;
    @Column(name = "legal_balls", nullable = false)
    private Integer legalBalls;
    @Column(name = "target_runs")
    private Integer targetRuns;

    public Integer getTargetRuns() { return targetRuns; }
    public void setTargetRuns(Integer value) { targetRuns = value; }

    public Long getSequenceNumber() { return sequenceNumber; }
    public void setSequenceNumber(Long value) { sequenceNumber = value; }
    public Integer getCycleNumber() { return cycleNumber; }
    public void setCycleNumber(Integer value) { cycleNumber = value; }
    public Boolean getLegal() { return legal; }
    public void setLegal(Boolean value) { legal = value; }
    public Integer getInningsRuns() { return inningsRuns; }
    public void setInningsRuns(Integer value) { inningsRuns = value; }
    public Integer getInningsWickets() { return inningsWickets; }
    public void setInningsWickets(Integer value) { inningsWickets = value; }
    public Integer getLegalBalls() { return legalBalls; }
    public void setLegalBalls(Integer value) { legalBalls = value; }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "innings", nullable = false)
    private Integer innings;

    @Column(name = "over_number", nullable = false)
    private Integer overNumber;

    @Column(name = "ball_number", nullable = false)
    private Integer ballNumber;

    @Column(name = "batsman_name", nullable = false, length = 100)
    private String batsmanName;

    @Column(name = "non_striker_name", length = 100)
    private String nonStrikerName;
    public String getNonStrikerName() { return nonStrikerName; }
    public void setNonStrikerName(String name) { nonStrikerName = name; }

    @Column(name = "bowler_name", nullable = false, length = 100)
    private String bowlerName;

    @Column(name = "runs", nullable = false)
    private Integer runs = 0;

    @Column(name = "extras", nullable = false)
    private Integer extras = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", length = 20)
    private ExtraType extraType;

    @Column(name = "is_wicket", nullable = false)
    private Boolean isWicket = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "dismissal_type", length = 30)
    private DismissalType dismissalType;

    @Column(name = "dismissed_player", length = 100)
    private String dismissedPlayer;

    @Column(name = "fielder_name", length = 100)
    private String fielderName;

    public String getFielderName() { return fielderName; }
    public void setFielderName(String value) { fielderName = value; }

    @Column(name = "commentary", length = 1000)
    private String commentary;

    public Match getMatch() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    public Integer getInnings() {
        return innings;
    }

    public void setInnings(Integer innings) {
        this.innings = innings;
    }

    public Integer getOverNumber() {
        return overNumber;
    }

    public void setOverNumber(Integer overNumber) {
        this.overNumber = overNumber;
    }

    public Integer getBallNumber() {
        return ballNumber;
    }

    public void setBallNumber(Integer ballNumber) {
        this.ballNumber = ballNumber;
    }

    public String getBatsmanName() {
        return batsmanName;
    }

    public void setBatsmanName(String batsmanName) {
        this.batsmanName = batsmanName;
    }

    public String getBowlerName() {
        return bowlerName;
    }

    public void setBowlerName(String bowlerName) {
        this.bowlerName = bowlerName;
    }

    public Integer getRuns() {
        return runs;
    }

    public void setRuns(Integer runs) {
        this.runs = runs;
    }

    public Integer getExtras() {
        return extras;
    }

    public void setExtras(Integer extras) {
        this.extras = extras;
    }

    public ExtraType getExtraType() {
        return extraType;
    }

    public void setExtraType(ExtraType extraType) {
        this.extraType = extraType;
    }

    public Boolean getIsWicket() {
        return isWicket;
    }

    public void setIsWicket(Boolean isWicket) {
        this.isWicket = isWicket;
    }

    public DismissalType getDismissalType() {
        return dismissalType;
    }

    public void setDismissalType(DismissalType dismissalType) {
        this.dismissalType = dismissalType;
    }

    public String getDismissedPlayer() {
        return dismissedPlayer;
    }

    public void setDismissedPlayer(String dismissedPlayer) {
        this.dismissedPlayer = dismissedPlayer;
    }

    public String getCommentary() {
        return commentary;
    }

    public void setCommentary(String commentary) {
        this.commentary = commentary;
    }
}
