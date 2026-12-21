package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.LeaderboardEntry;
import com.krickbuzz.live.dto.PredictionWindow;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.PredictionService;
import com.krickbuzz.live.auth.AuthPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {
    private final DeliveryService matches;
    private final PredictionService predictions;

    public PredictionController(DeliveryService matches, PredictionService predictions) {
        this.matches = matches;
        this.predictions = predictions;
    }

    @GetMapping("/leaderboard")
    public List<LeaderboardEntry> leaderboard(@PathVariable String id) {
        return predictions.leaderboard(matches.resolve(id).id());
    }

    @GetMapping("/prediction-window")
    public PredictionWindow window(@PathVariable String id) {
        return predictions.window(matches.resolve(id).id());
    }

    @PostMapping("/predictions")
    public PredictionService.PredictionReceipt submit(@PathVariable String id,
            @AuthenticationPrincipal AuthPrincipal fan, @Valid @RequestBody PredictionRequest request) {
        var match = matches.resolve(id);
        return predictions.submit(match.id(), fan.id(), request.innings(), request.over(), request.bucket());
    }

    public record PredictionRequest(@Min(1) @Max(2) int innings, @Min(1) @Max(20) int over,
                                    @NotBlank @Pattern(regexp = "0-5|6-10|11\\+") String bucket) {}
}
