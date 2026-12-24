package com.krickbuzz.live.controller;

import com.krickbuzz.live.ai.GeminiClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiStatusController {
    private final GeminiClient ai;

    public AiStatusController(GeminiClient ai) { this.ai = ai; }

    @GetMapping("/status")
    public GeminiClient.ProviderStatus status() { return ai.status(); }

    @GetMapping("/providers")
    public java.util.List<GeminiClient.ProviderStatus> providers() { return ai.providerStatuses(); }
}
