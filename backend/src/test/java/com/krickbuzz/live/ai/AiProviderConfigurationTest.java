package com.krickbuzz.live.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiProviderConfigurationTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void autoSelectsTheOnlyConfiguredProviderAndItsModel() {
        var gemini = configured("auto", "", "gemini-secret", "", "", "gemini-test-model", "groq-test-model");
        assertEquals("gemini", gemini.providerName());
        assertEquals("gemini-test-model", gemini.modelName());
        assertTrue(gemini.configured());

        var groq = configured("auto", "", "", "groq-secret", "", "gemini-test-model", "groq-test-model");
        assertEquals("groq", groq.providerName());
        assertEquals("groq-test-model", groq.modelName());
    }

    @Test
    void explicitProviderKeepsItsOwnCredentialAndDefaultModel() {
        var gemini = configured("gemini", "generic-secret", "gemini-secret", "groq-secret", "", "gemini-model", "groq-model");
        assertEquals("gemini", gemini.providerName());
        assertEquals("gemini-model", gemini.modelName());
        assertTrue(gemini.configured());

        var groq = configured("groq", "generic-secret", "gemini-secret", "groq-secret", "", "gemini-model", "groq-model");
        assertEquals("groq", groq.providerName());
        assertEquals("groq-model", groq.modelName());
    }

    @Test
    void genericKeyStillWorksAndModelOverrideWins() {
        var client = configured("auto", "generic-secret", "", "", "custom-model", "gemini-model", "groq-model");
        assertEquals("groq", client.providerName());
        assertEquals("custom-model", client.modelName());
        assertTrue(client.configured());
        assertFalse(configured("auto", "", "", "", "", "gemini-model", "groq-model").configured());
    }

    @Test
    void staleGroqModelOverrideDoesNotBreakGeminiSelection() {
        var client = configured("gemini", "", "gemini-secret", "", "openai/gpt-oss-20b", "gemini-model", "groq-model");
        assertEquals("gemini", client.providerName());
        assertEquals("gemini-model", client.modelName());
    }

    private GeminiClient configured(String provider, String generic, String gemini, String groq,
                                    String model, String geminiModel, String groqModel) {
        return new GeminiClient(provider, generic, gemini, groq, model, geminiModel, groqModel, JSON);
    }
}
