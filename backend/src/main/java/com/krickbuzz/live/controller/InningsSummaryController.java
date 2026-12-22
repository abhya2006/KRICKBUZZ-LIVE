package com.krickbuzz.live.controller;

import com.krickbuzz.live.ai.InningsSummaryService;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class InningsSummaryController {
    private final DeliveryService deliveries;
    private final InningsSummaryService summaries;
    public InningsSummaryController(DeliveryService deliveries, InningsSummaryService summaries) {
        this.deliveries = deliveries; this.summaries = summaries;
    }

    @GetMapping("/api/matches/{id}/innings-summaries")
    public List<InningsSummaryService.Summary> summaries(@PathVariable String id,
            @RequestParam(required = false) Integer cycle, @RequestParam(required = false) Integer innings) {
        if ((cycle == null) != (innings == null)) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "cycle and innings must be supplied together.");
        return summaries.get(deliveries.resolve(id).id(), cycle, innings);
    }
}
