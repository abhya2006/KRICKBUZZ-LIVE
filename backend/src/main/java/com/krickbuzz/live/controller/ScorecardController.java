package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.ScorecardDto;
import com.krickbuzz.live.repository.BallRepository;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.ScorecardCalculator;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ScorecardController {
    private final DeliveryService deliveries;
    private final BallRepository balls;

    public ScorecardController(DeliveryService deliveries, BallRepository balls) {
        this.deliveries = deliveries;
        this.balls = balls;
    }

    @GetMapping("/api/matches/{id}/scorecard")
    @Transactional(readOnly = true)
    public ScorecardDto scorecard(@PathVariable String id) {
        var match = deliveries.resolve(id);
        var last = balls.findTopByMatchIdOrderBySequenceNumberDesc(match.id()).orElse(null);
        if (last == null) return new ScorecardDto(0, 0, List.of());
        return ScorecardCalculator.calculate(last.getCycleNumber(), last.getSequenceNumber(),
                balls.findByMatchIdAndCycleNumberAndSequenceNumberLessThanEqualOrderBySequenceNumberAsc(
                        match.id(), last.getCycleNumber(), last.getSequenceNumber()));
    }
}
