package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.ScorecardDto;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.ScorecardCalculator;
import com.krickbuzz.live.service.PlayerRoster;
import com.krickbuzz.live.service.ScorecardCache;
import com.krickbuzz.live.engine.PlayerRotation;
import com.krickbuzz.live.engine.ScoreState;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ScorecardController {
    private final DeliveryService deliveries;
    private final BallRepository balls;
    private final PlayerRoster roster;
    private final ScorecardCache cache;

    public ScorecardController(DeliveryService deliveries, BallRepository balls, PlayerRoster roster, ScorecardCache cache) {
        this.deliveries = deliveries;
        this.balls = balls;
        this.roster = roster;
        this.cache = cache;
    }

    @GetMapping("/api/matches/{id}/scorecard")
    @Transactional(readOnly = true)
    public ScorecardDto scorecard(@PathVariable String id) {
        var match = deliveries.resolve(id);
        var last = balls.findTopByMatchIdOrderBySequenceNumberDesc(match.id()).orElse(null);
        if (last == null) return new ScorecardDto(0, 0, List.of(), null);
        return cache.getOrCompute(match.id(), last.getSequenceNumber(), () -> calculate(match, last));
    }

    private ScorecardDto calculate(DeliveryService.MatchRef match, com.krickbuzz.live.entity.Ball last) {
        var card = ScorecardCalculator.calculate(last.getCycleNumber(), last.getSequenceNumber(),
                balls.findByMatchIdAndCycleNumberAndSequenceNumberLessThanEqualOrderBySequenceNumberAsc(
                        match.id(), last.getCycleNumber(), last.getSequenceNumber()));
        var next = ScoreState.beforeNext(last);
        var batting = roster.players(match.id(), next.innings() == 1 ? "HOME" : "AWAY");
        var bowling = roster.players(match.id(), next.innings() == 1 ? "AWAY" : "HOME");
        if (batting.size() < 11 || bowling.isEmpty()) return card;
        var pair = PlayerRotation.next(last, next, batting);
        var onField = new ScorecardDto.OnField(next.innings(), pair.striker(), pair.nonStriker(),
                PlayerRotation.bowler(next.nextOver(), bowling));
        return new ScorecardDto(card.cycle(), card.sequence(), card.innings(), onField);
    }
}
