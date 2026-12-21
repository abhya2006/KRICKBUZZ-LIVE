package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.DeliveryService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BroadcastController {
    private final DeliveryService matches;
    private final String videoId;

    public BroadcastController(DeliveryService matches, @Value("${app.broadcast.youtube-video-id:}") String videoId) {
        this.matches = matches;
        this.videoId = videoId != null && videoId.trim().matches("[A-Za-z0-9_-]{11}") ? videoId.trim() : null;
    }

    public record Broadcast(String provider, String videoId) {}

    @GetMapping("/api/matches/{id}/broadcast")
    public Broadcast broadcast(@PathVariable String id) {
        var match = matches.resolve(id);
        return new Broadcast("youtube", "demo".equals(match.publicId()) ? videoId : null);
    }
}
