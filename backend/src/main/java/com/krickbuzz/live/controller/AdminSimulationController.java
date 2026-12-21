package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdminSimulationController {
    private final DeliveryService deliveries;
    public AdminSimulationController(DeliveryService deliveries) { this.deliveries = deliveries; }

    @PostMapping("/api/matches/{id}/simulate")
    public DeliveryDto simulate(@PathVariable String id) {
        if (!"demo".equals(id)) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Only the demo match can be simulated.");
        return deliveries.simulateDemo();
    }
}
