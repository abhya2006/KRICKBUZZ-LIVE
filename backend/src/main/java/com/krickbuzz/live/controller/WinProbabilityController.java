package com.krickbuzz.live.controller;

import com.krickbuzz.live.prediction.WinProbabilityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WinProbabilityController {
    private final WinProbabilityService service;
    public WinProbabilityController(WinProbabilityService service) { this.service = service; }

    @GetMapping("/api/matches/{id}/win-probability")
    public WinProbabilityService.Estimate estimate(@PathVariable String id) { return service.estimate(id); }
}
