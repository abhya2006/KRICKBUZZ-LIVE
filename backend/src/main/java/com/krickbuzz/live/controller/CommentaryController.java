package com.krickbuzz.live.controller;

import com.krickbuzz.live.ai.CommentaryStore;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CommentaryController {
    private final DeliveryService matches;
    private final CommentaryStore store;
    public CommentaryController(DeliveryService matches, CommentaryStore store) { this.matches = matches; this.store = store; }

    @GetMapping("/api/matches/{id}/commentary")
    public List<CommentaryStore.Line> recent(@PathVariable String id) { return store.recent(matches.resolve(id).id()); }
}
