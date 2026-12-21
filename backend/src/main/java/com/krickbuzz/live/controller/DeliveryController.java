package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class DeliveryController {
    private final DeliveryService deliveries;

    public DeliveryController(DeliveryService deliveries) { this.deliveries = deliveries; }

    @GetMapping("/api/matches/{id}/balls")
    public BallPage balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
        if (since < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "since must be nonnegative");
        return new BallPage(deliveries.readAfter(deliveries.resolve(id), since));
    }

    public record BallPage(List<DeliveryDto> balls) {}

    @GetMapping("/api/matches/{id}/snapshot")
    public BallPage snapshot(@PathVariable String id) {
        return new BallPage(deliveries.recent(deliveries.resolve(id)));
    }
}
