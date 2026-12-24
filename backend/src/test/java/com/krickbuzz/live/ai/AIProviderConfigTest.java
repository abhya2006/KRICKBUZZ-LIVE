package com.krickbuzz.live.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.List;
import java.util.Set;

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

    @Test
    void quotaFailurePassesTheSameFactsAndFieldsToTheConfiguredBackup() {
        var json = new ObjectMapper();
        var facts = Map.of("RUNS", "42");
        var fields = Set.of("RUNS");
        var fallback = new GeminiClient("gemini", "test-key", "backup-model", json) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                assertEquals("Use stored facts", instruction);
                assertEquals(facts, suppliedFacts);
                assertEquals(fields, suppliedFields);
                return Map.of("RUNS", "The runs are {VALUE}.");
            }
        };
        var primary = new GeminiClient("groq", "test-key", "primary-model", json, fallback) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                throw new GeminiException(true, "Provider returned HTTP 429", true);
            }
        };
        assertEquals(Map.of("RUNS", "The runs are {VALUE}."), primary.templates("Use stored facts", facts, fields));
        var withoutPrimaryKey = new GeminiClient("groq", "", "primary-model", json, fallback);
        assertEquals("gemini", withoutPrimaryKey.status().provider());
        assertTrue(withoutPrimaryKey.configured());
    }

    @Test
    void providerFailureAlsoUsesConfiguredBackupWithoutChangingFacts() {
        var json = new ObjectMapper();
        var facts = Map.of("RUNS", "42");
        var fields = Set.of("RUNS");
        var fallback = new GeminiClient("openai", "backup-key", "backup-model", json) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                assertEquals(facts, suppliedFacts);
                assertEquals(fields, suppliedFields);
                return Map.of("RUNS", "Recorded runs: {VALUE}.");
            }
        };
        var primary = new GeminiClient("groq", "primary-key", "primary-model", json, fallback) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                throw new GeminiException(true, "Provider returned HTTP 503");
            }
        };
        assertEquals(Map.of("RUNS", "Recorded runs: {VALUE}."),
                primary.templates("Use stored facts", facts, fields));
    }

    @Test
    void configuredProviderPriorityBuildsOrderedBackups() {
        var backups = GeminiClient.configuredBackups("groq", "primary-model", "groq, openai, gemini",
                "", "", "", "openai-backup-model", "openai-key", "groq-key", "gemini-key",
                "gemini-backup-model", new ObjectMapper());

        assertEquals(List.of("openai", "gemini"), backups.stream().map(GeminiClient::status)
                .map(GeminiClient.ProviderStatus::provider).toList());
        assertEquals("openai-backup-model", backups.getFirst().status().model());
        assertEquals("gemini-backup-model", backups.get(1).status().model());
        assertTrue(backups.stream().noneMatch(client -> client.status().toString().contains("-key")));
    }

    @Test
    void skipsPriorityProvidersWithoutAModel() {
        var backups = GeminiClient.configuredBackups("groq", "primary-model", "groq,openai,gemini",
                "", "", "", "", "openai-key", "groq-key", "gemini-key",
                "gemini-backup-model", new ObjectMapper());

        assertEquals(List.of("gemini"), backups.stream().map(GeminiClient::status)
                .map(GeminiClient.ProviderStatus::provider).toList());
    }

    @Test
    void triesEveryConfiguredProviderInPriorityOrder() {
        var json = new ObjectMapper();
        var facts = Map.of("RUNS", "42");
        var fields = Set.of("RUNS");
        var gemini = new GeminiClient("gemini", "gemini-key", "gemini-model", json) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                throw new GeminiException(true, "Gemini unavailable");
            }
        };
        var openai = new GeminiClient("openai", "openai-key", "openai-model", json) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                assertEquals(facts, suppliedFacts);
                assertEquals(fields, suppliedFields);
                return Map.of("RUNS", "Recorded runs are {VALUE}.");
            }
        };
        var groq = new GeminiClient("groq", "groq-key", "groq-model", json, List.of(gemini, openai)) {
            @Override Map<String, String> requestTemplates(String instruction, Map<String, String> suppliedFacts,
                                                            Set<String> suppliedFields) {
                throw new GeminiException(true, "Groq returned HTTP 429", true);
            }
        };

        assertEquals(Map.of("RUNS", "Recorded runs are {VALUE}."),
                groq.templates("Use verified facts only", facts, fields));
    }

    @Test
    void healthListsProvidersInOrderWithoutExposingKeys() {
        var client = new GeminiClient("groq", "groq-secret", "groq-model", new ObjectMapper(), List.of(
                new GeminiClient("gemini", "gemini-secret", "gemini-model", new ObjectMapper()),
                new GeminiClient("openai", "openai-secret", "openai-model", new ObjectMapper())));

        var statuses = client.providerStatuses();
        assertEquals(List.of("groq", "gemini", "openai"), statuses.stream()
                .map(GeminiClient.ProviderStatus::provider).toList());
        String rendered = statuses.toString();
        assertTrue(!rendered.contains("groq-secret") && !rendered.contains("gemini-secret")
                && !rendered.contains("openai-secret"));
    }
}
