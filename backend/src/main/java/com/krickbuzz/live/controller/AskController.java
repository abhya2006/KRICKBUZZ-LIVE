package com.krickbuzz.live.controller;

import com.krickbuzz.live.ai.AskService;
import com.krickbuzz.live.service.DeliveryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController
public class AskController {
    private final DeliveryService matches;
    private final AskService ask;
    public AskController(DeliveryService matches, AskService ask) { this.matches = matches; this.ask = ask; }

    @PostMapping("/api/matches/{id}/ask")
    public Answer ask(@PathVariable String id, @Valid @RequestBody Question request) {
        return new Answer(ask.answer(matches.resolve(id).id(), request.question()));
    }
    public record Question(@NotBlank @Size(max = 300) String question) {}
    public record Answer(String answer) {}
}
