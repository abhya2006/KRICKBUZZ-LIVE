package com.krickbuzz.live.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AIProviderConfigTest {
    @Test
    void acceptsOpenAiProviderAndKeepsApiKeyOutOfStatus() {
        var client = new GeminiClient("openai", "test-secret", "gpt-6-luna", new ObjectMapper());
        var status = client.status();

        assertEquals("openai", status.provider());
        assertEquals("gpt-6-luna", status.model());
        assertTrue(status.configured());
        org.junit.jupiter.api.Assertions.assertFalse(status.toString().contains("test-secret"));
    }

    @Test
    void selectsOnlyTheKeyForTheChosenProvider() {
        assertEquals("gemini-secret", GeminiClient.keyForProvider("gemini", "openai-secret", "groq-secret", "gemini-secret"));
        assertEquals("groq-secret", GeminiClient.keyForProvider("groq", "openai-secret", "groq-secret", "gemini-secret"));
        assertEquals("openai-secret", GeminiClient.keyForProvider("openai", "openai-secret", "groq-secret", "gemini-secret"));
    }

    @Test
    void doesNotUseGroqModelIdForGemini() {
        assertEquals("gemini-3.5-flash-lite", GeminiClient.modelForProvider("gemini", "openai/gpt-oss-20b", "gemini-3.5-flash-lite"));
        assertEquals("custom-gemini-model", GeminiClient.modelForProvider("gemini", "custom-gemini-model", "gemini-3.5-flash-lite"));
        assertEquals("openai/gpt-oss-20b", GeminiClient.modelForProvider("groq", "openai/gpt-oss-20b", "gemini-3.5-flash-lite"));
    }
}
