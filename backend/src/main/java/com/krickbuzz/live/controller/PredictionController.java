package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.LeaderboardEntry;
import com.krickbuzz.live.dto.PredictionWindow;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.PredictionService;
import org.springframework.web.bind.annotation.GetMapping;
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
}
