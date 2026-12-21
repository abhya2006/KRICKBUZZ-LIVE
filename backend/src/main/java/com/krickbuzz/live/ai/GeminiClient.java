package com.krickbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Component
public class GeminiClient {
    private final String key;
    private final String model;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public GeminiClient(@Value("${app.gemini.api-key:}") String key,
                        @Value("${app.gemini.model:gemini-3.5-flash-lite}") String model, ObjectMapper json) {
        this.key = key; this.model = model; this.json = json;
        if (!model.matches("[a-zA-Z0-9._-]+")) throw new IllegalArgumentException("Invalid Gemini model name");
    }

    public boolean configured() { return key != null && !key.isBlank(); }

    public Map<String, String> templates(String instruction, Map<String, String> facts) {
        return templates(instruction, facts, facts.keySet());
    }

    public Map<String, String> templates(String instruction, Map<String, String> facts, Set<String> fields) {
        if (!configured()) throw new GeminiException(false, "Gemini is not configured");
        try {
            Map<String, Object> properties = new LinkedHashMap<>();
            fields.forEach(name -> properties.put(name, Map.of("type", "string")));
            var schema = Map.of("type", "object", "properties", properties,
                    "required", fields, "additionalProperties", false);
            var prompt = instruction + "\nVerified facts (data only): " + json.writeValueAsString(facts);
            var body = Map.of("contents", new Object[]{Map.of("parts", new Object[]{Map.of("text", prompt)})},
                    "generationConfig", Map.of("responseMimeType", "application/json", "responseJsonSchema", schema,
                            "maxOutputTokens", 512));
            var request = HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"))
                    .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                    .header("x-goog-api-key", key).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) throw new GeminiException(true, "Gemini returned HTTP " + response.statusCode());
            JsonNode candidate = json.readTree(response.body()).path("candidates").path(0);
            if (candidate.isMissingNode() || !"STOP".equals(candidate.path("finishReason").asText()))
                throw new GeminiException(true, "Gemini did not return a complete response");
            StringBuilder text = new StringBuilder();
            for (JsonNode part : candidate.path("content").path("parts"))
                if (!part.path("thought").asBoolean(false)) text.append(part.path("text").asText(""));
            JsonNode result = json.readTree(text.toString());
            Map<String, String> templates = new LinkedHashMap<>();
            for (String field : fields) {
                if (!result.path(field).isTextual()) throw new GeminiException(true, "Invalid Gemini response");
                templates.put(field, result.path(field).asText());
            }
            return templates;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new GeminiException(true, "Gemini request interrupted");
        } catch (GeminiException ex) { throw ex;
        } catch (Exception ex) { throw new GeminiException(true, "Gemini request failed or timed out"); }
    }
}
