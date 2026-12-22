package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.SimulatorControlService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AdminSimulatorControlController {
    private final DeliveryService matches;
    private final SimulatorControlService control;

    public AdminSimulatorControlController(DeliveryService matches, SimulatorControlService control) {
        this.matches = matches;
        this.control = control;
    }

    @GetMapping("/api/admin/matches/{id}/simulator")
    public SimulatorState get(@PathVariable String id) {
        var match = demo(id);
        return new SimulatorState(control.isAutomaticEnabled(match.id()));
    }

    @PutMapping("/api/admin/matches/{id}/simulator")
    public SimulatorState set(@PathVariable String id, @Valid @RequestBody SimulatorRequest request) {
        var match = demo(id);
        if (!control.setAutomaticEnabled(match.id(), request.enabled()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Simulator control is unavailable for this match.");
        return new SimulatorState(request.enabled());
    }

    private DeliveryService.MatchRef demo(String id) {
        var match = matches.resolve(id);
        if (!"demo".equals(match.publicId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Only the demo match can be controlled.");
        return match;
    }

    public record SimulatorRequest(@NotNull Boolean enabled) { }
    public record SimulatorState(boolean automaticEnabled) { }
}

