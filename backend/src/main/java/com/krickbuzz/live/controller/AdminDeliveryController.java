package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.engine.DeliveryOutcome;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;
import com.krickbuzz.live.service.DeliveryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AdminDeliveryController {
    private final DeliveryService deliveries;
    public AdminDeliveryController(DeliveryService deliveries) {
        this.deliveries = deliveries;
    }

    @PostMapping("/api/admin/matches/{id}/deliveries")
    public DeliveryDto record(@PathVariable String id, @Valid @RequestBody ManualDelivery request) {
        var match = deliveries.resolve(id);
        if (!"demo".equals(match.publicId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Only the demo match accepts manual scoring.");
        if (request.runs() != 0 && request.runs() != 1 && request.runs() != 2 && request.runs() != 3
                && request.runs() != 4 && request.runs() != 6)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Batter runs must be 0, 1, 2, 3, 4 or 6.");
        try {
            return deliveries.recordManualDemo(new DeliveryOutcome(request.runs(), request.extras(), request.extraType(), request.dismissalType()), request.dismissedPlayer(), request.fielderName());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    public record ManualDelivery(@Min(0) @Max(6) int runs,
                                 @Min(0) @Max(6) int extras,
                                 ExtraType extraType,
                                 DismissalType dismissalType,
                                 @Size(max = 100) String dismissedPlayer,
                                 @Size(max = 100) String fielderName) { }
}

