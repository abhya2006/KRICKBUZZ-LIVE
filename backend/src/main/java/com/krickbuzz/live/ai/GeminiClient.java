package com.krickbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Component
public class GeminiClient {
    private final String provider;
    private final String key;
    private final String model;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private volatile Instant lastAttemptAt;
    private volatile Instant lastSuccessAt;
    private volatile String lastFailure;
    private volatile String retryAfterSeconds;
    private volatile String requestsRemaining;
    private volatile String tokensRemaining;
    private volatile String requestsReset;
    private volatile String tokensReset;
    private volatile Instant rateLimitedUntil;

    public GeminiClient(String key, String model, ObjectMapper json) {
        this("gemini", key, model, json);
    }

    public GeminiClient(@Value("${app.ai.provider:gemini}") String provider,
                        @Value("${app.ai.api-key:}") String configuredKey,
                        @Value("${app.ai.model:openai/gpt-oss-20b}") String configuredModel, ObjectMapper json) {
        this.provider = provider.toLowerCase(java.util.Locale.ROOT);
        this.key = configuredKey;
        this.model = configuredModel; this.json = json;
        if (!this.provider.equals("gemini") && !this.provider.equals("groq") && !this.provider.equals("openai"))
            throw new IllegalArgumentException("AI_PROVIDER must be gemini, groq, or openai");
        if (!model.matches("[a-zA-Z0-9._/-]+")) throw new IllegalArgumentException("Invalid AI model name");
    }

    @Autowired
    public GeminiClient(@Value("${app.ai.provider:gemini}") String provider,
                        @Value("${app.ai.openai-key:}") String openAiKey,
                        @Value("${app.ai.groq-key:}") String groqKey,
                        @Value("${app.ai.gemini-key:}") String geminiKey,
                        @Value("${app.ai.model:openai/gpt-oss-20b}") String configuredModel,
                        ObjectMapper json) {
        this(provider, keyForProvider(provider, openAiKey, groqKey, geminiKey), configuredModel, json);
    }

    static String keyForProvider(String provider, String openAiKey, String groqKey, String geminiKey) {
        return switch (provider.toLowerCase(java.util.Locale.ROOT)) {
            case "openai" -> openAiKey;
            case "groq" -> groqKey;
            case "gemini" -> geminiKey;
            default -> throw new IllegalArgumentException("AI_PROVIDER must be gemini, groq, or openai");
        };
    }

    @Autowired
    public GeminiClient(@Value("${app.ai.provider:auto}") String requestedProvider,
                        @Value("${app.ai.api-key:}") String genericKey,
                        @Value("${app.ai.gemini-api-key:}") String geminiKey,
                        @Value("${app.ai.groq-api-key:}") String groqKey,
                        @Value("${app.ai.model:}") String configuredModel,
                        @Value("${app.ai.gemini-model:gemini-3.5-flash-lite}") String geminiModel,
                        @Value("${app.ai.groq-model:openai/gpt-oss-20b}") String groqModel,
                        ObjectMapper json) {
        this(resolveProvider(requestedProvider, geminiKey, groqKey), resolveKey(requestedProvider, genericKey, geminiKey, groqKey),
                resolveModel(resolveProvider(requestedProvider, geminiKey, groqKey), configuredModel, geminiModel, groqModel),
                geminiModel, groqModel, json);
    }

    private GeminiClient(String provider, String key, String model, String geminiModel, String groqModel, ObjectMapper json) {
        this.provider = provider.toLowerCase(java.util.Locale.ROOT);
        this.key = key;
        this.model = firstNonBlank(model, this.provider.equals("gemini") ? geminiModel : groqModel);
        this.json = json;
        if (!this.provider.equals("gemini") && !this.provider.equals("groq")) throw new IllegalArgumentException("AI_PROVIDER must be auto, gemini or groq");
        if (this.model == null || !this.model.matches("[a-zA-Z0-9._/-]+")) throw new IllegalArgumentException("Invalid AI model name");
    }

    private static String resolveProvider(String requested, String geminiKey, String groqKey) {
        String value = requested == null ? "auto" : requested.trim().toLowerCase(java.util.Locale.ROOT);
        if (value.equals("gemini") || value.equals("groq")) return value;
        if (!value.equals("auto") && !value.isBlank()) throw new IllegalArgumentException("AI_PROVIDER must be auto, gemini or groq");
        if (groqKey != null && !groqKey.isBlank()) return "groq";
        if (geminiKey != null && !geminiKey.isBlank()) return "gemini";
        return "groq";
    }

    private static String resolveKey(String requested, String genericKey, String geminiKey, String groqKey) {
        String provider = resolveProvider(requested, geminiKey, groqKey);
        String preferred = provider.equals("gemini") ? geminiKey : groqKey;
        return preferred != null && !preferred.isBlank() ? preferred : genericKey;
    }

    private static String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String resolveModel(String provider, String configured, String geminiModel, String groqModel) {
        // Groq IDs commonly include an organization prefix (for example openai/...).
        // Ignore a stale Groq-style global override when Gemini is selected.
        if (provider.equals("gemini") && configured != null && configured.contains("/")) return geminiModel;
        return firstNonBlank(configured, provider.equals("gemini") ? geminiModel : groqModel);
    }

    String providerName() { return provider; }
    String modelName() { return model; }

    public boolean configured() { return key != null && !key.isBlank(); }

    public ProviderStatus status() {
        return new ProviderStatus(provider, model, configured(), lastAttemptAt, lastSuccessAt, lastFailure,
                retryAfterSeconds, requestsRemaining, tokensRemaining, requestsReset, tokensReset, rateLimitedUntil);
    }

    public boolean rateLimited() { return rateLimitedUntil != null && rateLimitedUntil.isAfter(Instant.now()); }

    public Map<String, String> templates(String instruction, Map<String, String> facts) {
        return templates(instruction, facts, facts.keySet());
    }

    public Map<String, String> templates(String instruction, Map<String, String> facts, Set<String> fields) {
        if (rateLimited()) throw new GeminiException(true, provider + " is temporarily rate limited", true);
        lastAttemptAt = Instant.now();
        if (!configured()) {
            lastFailure = "Provider key is not configured";
            throw new GeminiException(false, provider + " is not configured");
        }
        try {
            Map<String, Object> properties = new LinkedHashMap<>();
            fields.forEach(name -> properties.put(name, Map.of("type", "string")));
            var schema = Map.of("type", "object", "properties", properties,
                    "required", fields, "additionalProperties", false);
            var prompt = instruction + "\nVerified facts (data only): " + json.writeValueAsString(facts);
            HttpRequest request;
            if (provider.equals("groq") || provider.equals("openai")) {
                var body = Map.of("model", model,
                        "messages", new Object[]{Map.of("role", "system", "content", instruction + " Return only a JSON object with these string fields: " + String.join(", ", fields) + ". Use only the verified facts supplied by the user."),
                                Map.of("role", "user", "content", "Verified facts (data only): " + json.writeValueAsString(facts))},
                        "response_format", Map.of("type", "json_object"), "max_completion_tokens", 512,
                        "reasoning_effort", "low", "temperature", 0.2);
                if (provider.equals("openai")) {
                    var openAiBody = new LinkedHashMap<String, Object>(body);
                    openAiBody.remove("reasoning_effort");
                    request = HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/chat/completions"))
                            .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                            .header("Authorization", "Bearer " + key)
                            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(openAiBody))).build();
                } else request = HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                        .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + key).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            } else {
                var body = Map.of("contents", new Object[]{Map.of("parts", new Object[]{Map.of("text", prompt)})},
                        "generationConfig", Map.of("responseMimeType", "application/json", "responseJsonSchema", schema,
                                "maxOutputTokens", 512));
                request = HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"))
                        .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                        .header("x-goog-api-key", key).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
            }
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            retryAfterSeconds = response.headers().firstValue("retry-after").orElse(null);
            requestsRemaining = response.headers().firstValue("x-ratelimit-remaining-requests").orElse(null);
            tokensRemaining = response.headers().firstValue("x-ratelimit-remaining-tokens").orElse(null);
            requestsReset = response.headers().firstValue("x-ratelimit-reset-requests").orElse(null);
            tokensReset = response.headers().firstValue("x-ratelimit-reset-tokens").orElse(null);
            if (response.statusCode() / 100 != 2) {
                lastFailure = "Provider returned HTTP " + response.statusCode();
                boolean limited = response.statusCode() == 429;
                if (limited) {
                    long retryAfter = response.headers().firstValue("retry-after")
                            .map(GeminiClient::parseRetryAfter).orElse(0L);
                    long requestsResetSeconds = parseReset(requestsReset);
                    long seconds = Math.max(retryAfter, requestsResetSeconds);
                    rateLimitedUntil = Instant.now().plusSeconds(Math.max(30, Math.min(seconds, 86_400)));
                }
                throw new GeminiException(true, provider + " returned HTTP " + response.statusCode(), limited);
            }
            JsonNode root = json.readTree(response.body());
            String responseText;
            if (provider.equals("groq") || provider.equals("openai")) {
                responseText = root.path("choices").path(0).path("message").path("content").asText("");
                if (responseText.isBlank()) throw new GeminiException(true, "Groq returned an empty response");
            } else {
                JsonNode candidate = root.path("candidates").path(0);
                if (candidate.isMissingNode() || !"STOP".equals(candidate.path("finishReason").asText()))
                    throw new GeminiException(true, "Gemini did not return a complete response");
                StringBuilder text = new StringBuilder();
                for (JsonNode part : candidate.path("content").path("parts"))
                    if (!part.path("thought").asBoolean(false)) text.append(part.path("text").asText(""));
                responseText = text.toString();
            }
            JsonNode result = json.readTree(responseText);
            Map<String, String> templates = new LinkedHashMap<>();
            for (String field : fields) {
                if (!result.path(field).isTextual()) throw new GeminiException(true, "Invalid AI response");
                templates.put(field, result.path(field).asText());
            }
            lastSuccessAt = Instant.now();
            lastFailure = null;
            return templates;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            lastFailure = "Provider request interrupted";
            throw new GeminiException(true, "Gemini request interrupted");
        } catch (GeminiException ex) { throw ex;
        } catch (Exception ex) {
            lastFailure = ex instanceof java.net.http.HttpTimeoutException ? "Provider request timed out" : "Provider returned an invalid response";
            throw new GeminiException(true, "AI request failed or timed out");
        }
    }

    public record ProviderStatus(String provider, String model, boolean configured,
                                 Instant lastAttemptAt, Instant lastSuccessAt, String lastFailure,
                                 String retryAfterSeconds, String requestsRemaining, String tokensRemaining,
                                 String requestsReset, String tokensReset, Instant rateLimitedUntil) {}

    private static long parseRetryAfter(String value) {
        try { return Long.parseLong(value.trim()); } catch (NumberFormatException ignored) { return 300L; }
    }

    private static long parseReset(String value) {
        if (value == null || value.isBlank()) return 300L;
        var matcher = java.util.regex.Pattern.compile("(\\d+)(h|m|s)").matcher(value.toLowerCase(java.util.Locale.ROOT));
        long total = 0;
        while (matcher.find()) {
            long amount = Long.parseLong(matcher.group(1));
            total += amount * switch (matcher.group(2)) { case "h" -> 3600; case "m" -> 60; default -> 1; };
        }
        return total == 0 ? 300L : total;
    }
}
