package com.krickbuzz.live;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.ai.CommentaryStore;
import com.krickbuzz.live.ai.GeminiClient;
import com.krickbuzz.live.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/** Makes real Gemini requests. Use a disposable database and an enabled API key. */
@EnabledIfEnvironmentVariable(named = "RUN_GEMINI_LIVE_TEST", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.simulator.enabled=false")
class GeminiLiveIntegrationTest {
    @LocalServerPort int port;
    @Autowired GeminiClient gemini;
    @Autowired DeliveryService deliveries;
    @Autowired CommentaryStore commentary;
    @Autowired ObjectMapper json;

    @Test
    void generatesAndPersistsCommentaryAndAnswersFromMatchData() throws Exception {
        assertTrue(gemini.configured(), "GEMINI_API_KEY is required for the live test");
        var delivery = deliveries.simulateDemo();
        var match = deliveries.resolve("demo");
        long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
        boolean done = false;
        while (System.nanoTime() < deadline) {
            done = commentary.recent(match.id()).stream().anyMatch(line -> line.sequence() == delivery.sequence()
                    && "DONE".equals(line.status()) && line.commentary() != null && !line.commentary().isBlank());
            if (done) break;
            Thread.sleep(1000);
        }
        assertTrue(done, "Gemini commentary did not finish within the test timeout");
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/matches/demo/ask"))
                .timeout(Duration.ofSeconds(30)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"question\":\"What is the run rate?\"}")).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertFalse(json.readTree(response.body()).path("answer").asText().isBlank());
    }
}
