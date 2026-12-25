package com.krickbuzz.live.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AskGroundingTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void returnsNaturalAnswerUsingOnlyVerifiedFactPlaceholders() {
        String answer = provider("openai", "The current score is {CURRENT_SCORE}.")
                .answerQuestion("What is the current score?", Map.of("CURRENT_SCORE", "144/3"));

        assertEquals("The current score is 144/3.", answer);
    }

    @Test
    void rejectsInventedNumbersAndFailsOverToAnotherProvider() {
        GeminiClient backup = provider("gemini", "The current score is {CURRENT_SCORE}.");
        GeminiClient primary = new GeminiClient("openai", "test-key", "test-model", json, List.of(backup)) {
            @Override
            Map<String, String> requestTemplates(String instruction, Map<String, String> facts, Set<String> fields) {
                return Map.of("ANSWER", "The current score is 999/8.");
            }
        };

        String answer = primary.answerQuestion("What is the current score?", Map.of("CURRENT_SCORE", "144/3"));

        assertEquals("The current score is 144/3.", answer);
    }

    private GeminiClient provider(String name, String template) {
        return new GeminiClient(name, "test-key", "test-model", json) {
            @Override
            Map<String, String> requestTemplates(String instruction, Map<String, String> facts, Set<String> fields) {
                return Map.of("ANSWER", template);
            }
        };
    }
}
