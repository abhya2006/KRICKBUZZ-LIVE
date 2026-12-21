package com.krickbuzz.live.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.ai.GeminiClient;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ChatModerationServiceTest {
    @Test void allowsOnlyAiApprovedMessages() {
        var service = new ChatModerationService(modelResult("ALLOW"));
        assertDoesNotThrow(() -> service.requireAllowed("Great over, well played!"));
    }

    @Test void abusiveAiClassificationReturns422() {
        var service = new ChatModerationService(modelResult("BLOCK"));
        var error = assertThrows(ResponseStatusException.class, () -> service.requireAllowed("abusive text"));
        assertEquals(422, error.getStatusCode().value());
    }

    @Test void missingModerationModelFailsClosed() {
        var service = new ChatModerationService(new GeminiClient("", "gemini-3.5-flash-lite", new ObjectMapper()));
        var error = assertThrows(ResponseStatusException.class, () -> service.requireAllowed("hello"));
        assertEquals(503, error.getStatusCode().value());
    }

    private GeminiClient modelResult(String result) {
        return new GeminiClient("configured-for-test", "gemini-3.5-flash-lite", new ObjectMapper()) {
            @Override public boolean configured() { return true; }
            @Override public Map<String, String> templates(String prompt, Map<String, String> facts, Set<String> fields) {
                return Map.of("MODERATION_RESULT", result);
            }
        };
    }
}
