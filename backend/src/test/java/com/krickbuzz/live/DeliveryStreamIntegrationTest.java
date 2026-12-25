package com.krickbuzz.live;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.engine.BallGenerator;
import com.krickbuzz.live.ai.MatchFactsService;
import com.krickbuzz.live.ai.CommentaryStore;
import com.krickbuzz.live.engine.DeliveryOutcome;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;
import com.krickbuzz.live.entity.Prediction;
import com.krickbuzz.live.entity.PredictionType;
import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.auth.JwtTokenService;
import com.krickbuzz.live.repository.MatchRepository;
import com.krickbuzz.live.repository.PredictionRepository;
import com.krickbuzz.live.repository.UserRepository;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.SimulatorControlService;
import com.krickbuzz.live.service.PlayerRoster;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Run only against a fresh disposable PostgreSQL database. */
@EnabledIfEnvironmentVariable(named = "RUN_ENGINE_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.simulator.enabled=false", "app.ai.provider=gemini", "app.ai.provider-priority=gemini",
                "app.ai.gemini-key=", "app.ai.commentary-batch-delay=60000"})
class DeliveryStreamIntegrationTest {
    @LocalServerPort int port;
    @Value("${app.observability.enabled:false}") boolean observabilityEnabled;
    @Value("${app.observability.token:}") String observabilityToken;
    @Autowired DeliveryService deliveries;
    @Autowired ObjectMapper json;
    @Autowired MatchRepository matches;
    @Autowired PredictionRepository predictions;
    @Autowired UserRepository users;
    @Autowired MatchFactsService matchFacts;
    @Autowired CommentaryStore commentary;
    @Autowired SimulatorControlService simulatorControl;
    @Autowired JwtTokenService jwtTokens;
    @Autowired PlayerRoster roster;

    @TestConfiguration
    static class Outcomes {
        @Bean @Primary
        BallGenerator deterministicGenerator() {
            return new BallGenerator() {
                final AtomicInteger index = new AtomicInteger();
                final List<DeliveryOutcome> outcomes = List.of(
                        new DeliveryOutcome(0, 1, ExtraType.WIDE, null),
                        new DeliveryOutcome(2, 1, ExtraType.NO_BALL, null),
                        new DeliveryOutcome(4, 0, null, null),
                        new DeliveryOutcome(0, 0, null, DismissalType.CAUGHT),
                        new DeliveryOutcome(2, 0, null, null));
                @Override public DeliveryOutcome next() { return outcomes.get(index.getAndIncrement() % outcomes.size()); }
            };
        }
    }

    @Test
    void concurrentWritersAndClientsReplayWithoutGaps() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        verifyAuthContracts(client);
        URI metricsUri = URI.create("http://127.0.0.1:" + port + "/actuator/prometheus");
        var hiddenMetrics = client.send(HttpRequest.newBuilder(metricsUri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertNotEquals(200, hiddenMetrics.statusCode(), "Metrics must reject requests without the scrape token");
        if (observabilityEnabled) {
            assertFalse(observabilityToken.isBlank(), "The local observability profile requires a scrape token");
            var authorizedMetrics = client.send(HttpRequest.newBuilder(metricsUri)
                    .header("Authorization", "Bearer " + observabilityToken).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, authorizedMetrics.statusCode(), "Authorized metrics response: " + authorizedMetrics.body());
            assertTrue(authorizedMetrics.body().contains("krickbuzz_websocket_connections_active"));
        }
        assertTrue(deliveries.readAfter(deliveries.resolve("demo"), 0).isEmpty(), "Use a fresh disposable database");
        User fan = new User();
        fan.setUsername("prediction-fixture");
        fan.setEmail("prediction-fixture@example.test");
        fan.setPasswordHash("test-fixture");
        fan = users.saveAndFlush(fan);
        verifyAdminAuthorization(HttpClient.newHttpClient(), fan);
        var match = matches.findByPublicId("demo").orElseThrow();
        List<String> homeBatting = java.util.stream.IntStream.rangeClosed(1, 11).mapToObj(i -> "Home batter " + i).toList();
        List<String> awayBatting = java.util.stream.IntStream.rangeClosed(1, 11).mapToObj(i -> "Away batter " + i).toList();
        roster.configure(match.getId(), homeBatting, homeBatting.subList(6, 11), awayBatting, awayBatting.subList(6, 11));
        assertEquals("Home batter 1", roster.players(match.getId(), "HOME").getFirst().name());
        predictions.saveAndFlush(prediction(fan, match));
        User savedFan = fan;
        assertThrows(DataIntegrityViolationException.class, () -> predictions.saveAndFlush(prediction(savedFan, match)));
        Listener first = new Listener();
        Listener second = new Listener();
        WebSocket a = connect(client, first, 0);
        WebSocket b = connect(client, second, 0);
        try {
            try (ExecutorService writers = Executors.newFixedThreadPool(5)) {
                List<Future<?>> tasks = new ArrayList<>();
                for (int i = 0; i < 5; i++) tasks.add(writers.submit(deliveries::simulateDemo));
                for (Future<?> task : tasks) task.get(15, TimeUnit.SECONDS);
            }
            List<JsonNode> one = first.take(5);
            List<JsonNode> two = second.take(5);
            assertSequences(one, 1, 5);
            assertSequences(two, 1, 5);
            JsonNode fifth = one.get(4);
            assertEquals(10, fifth.path("inningsRuns").asInt());
            assertEquals(1, fifth.path("inningsWickets").asInt());
            assertEquals(3, fifth.path("legalBalls").asInt());
            assertEquals("0.3", fifth.path("overs").asText());
            assertEquals(20.0, fifth.path("runRate").asDouble());
            b.sendClose(WebSocket.NORMAL_CLOSURE, "reconnect").join();
            deliveries.simulateDemo();
            deliveries.simulateDemo();
            Listener resumed = new Listener();
            WebSocket c = connect(client, resumed, 3);
            try {
                assertSequences(resumed.take(4), 4, 7);
                deliveries.simulateDemo();
                assertSequences(resumed.take(1), 8, 8);
                assertSequences(first.take(3), 6, 8);
                var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
                        + "/api/matches/demo/balls?since=3")).GET().build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode());
                JsonNode body = json.readTree(response.body()).path("balls");
                assertEquals(5, body.size());
                assertEquals(4, body.get(0).path("sequence").asInt());
                assertEquals(8, body.get(4).path("sequence").asInt());
                assertEquals("ball", body.get(0).path("type").asText());
                assertEquals(4, body.get(0).path("seq").asInt());
                deliveries.simulateDemo();
                deliveries.simulateDemo();
                var leaders = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
                        + "/api/matches/demo/leaderboard")).GET().build(), HttpResponse.BodyHandlers.ofString());
                JsonNode leaderboard = json.readTree(leaders.body());
                assertEquals(200, leaders.statusCode());
                assertEquals(10, leaderboard.get(0).path("points").asInt());
                assertEquals(1, leaderboard.get(0).path("correctPredictions").asInt());
                assertEquals(1, leaderboard.get(0).path("rank").asInt());
                var facts = matchFacts.verified(match.getId(), "Who is the top scorer and what are the runs, wickets, overs and run rate?");
                assertTrue(facts.values().keySet().containsAll(List.of("TOP_SCORER", "RUNS", "WICKETS", "OVERS", "RUN_RATE")));
                assertEquals(10, commentary.recent(match.getId()).size());
                assertTrue(List.of("UNAVAILABLE", "FALLBACK").contains(commentary.recent(match.getId()).getFirst().status()),
                        "Without a configured provider, commentary may be waiting or already persisted from verified facts");
                var job = commentary.claim();
                assertNotNull(job);
                assertTrue(job.facts().keySet().containsAll(List.of("BOWLER", "BATTER", "OUTCOME")));
                commentary.failed(job);
                URI askUri = URI.create("http://127.0.0.1:" + port + "/api/matches/demo/ask");
                HttpClient askClient = HttpClient.newHttpClient();
                var unavailable = askClient.send(HttpRequest.newBuilder(askUri).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(
                        "{\"question\":\"What is the run rate?\"}")).build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(200, unavailable.statusCode());
                assertFalse(json.readTree(unavailable.body()).path("answer").asText().isBlank());
                Listener chatOne = new Listener();
                Listener chatTwo = new Listener();
                URI chatUri = URI.create("ws://127.0.0.1:" + port + "/ws/chat?matchId=demo");
                WebSocket chatA = client.newWebSocketBuilder().buildAsync(chatUri, chatOne).join();
                WebSocket chatB = client.newWebSocketBuilder().buildAsync(chatUri, chatTwo).join();
                try {
                    assertEquals(0, chatOne.take(1).get(0).size());
                    assertEquals(0, chatTwo.take(1).get(0).size());
                    long chatStarted = System.nanoTime();
                    URI postChat = URI.create("http://127.0.0.1:" + port + "/api/matches/demo/chat");
                    String fanToken = jwtTokens.issue(fan);
                    assertEquals(201, postChat(client, postChat, fanToken, "Great over").statusCode());
                    assertEquals("Great over", chatOne.take(1).get(0).get(0).path("content").asText());
                    assertEquals("Great over", chatTwo.take(1).get(0).get(0).path("content").asText());
                    long chatLatencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - chatStarted);
                    System.out.printf("Chat POST-to-two-client delivery: %dms%n", chatLatencyMs);
                    assertTrue(chatLatencyMs <= 1000, "Chat must reach connected clients within 1s");
                    var stillAuthenticated = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/me"))
                            .header("Authorization", "Bearer " + fanToken).GET().build(), HttpResponse.BodyHandlers.ofString());
                    assertEquals(200, stillAuthenticated.statusCode(), "Fan token should remain valid between chat writes");
                    assertEquals(201, postChat(client, postChat, fanToken, "Another good over").statusCode(),
                            "A second normal chat write with the same fan token should stay authenticated");
                    var abusive = postChat(client, postChat, fanToken, "you are an idiot");
                    assertEquals(422, abusive.statusCode(), "Abusive chat response: " + abusive.body());
                    for (int i = 0; i < 2; i++) assertEquals(201, postChat(client, postChat, fanToken, "Great innings " + i).statusCode());
                    assertEquals(429, postChat(client, postChat, fanToken, "One more delivery").statusCode());
                } finally {
                    chatA.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
                    chatB.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
                }
                benchmarkFiftyClients(client, 10);
                assertTrue(simulatorControl.isAutomaticEnabled(match.getId()));
                assertTrue(simulatorControl.setAutomaticEnabled(match.getId(), false));
                assertNull(deliveries.simulateAutomatic(), "A paused match must not receive an automatic ball");
                assertEquals(11, deliveries.latestSequence(deliveries.resolve("demo")));
                var manual = deliveries.recordManualDemo(new DeliveryOutcome(4, 1, ExtraType.NO_BALL, null), null);
                assertEquals(12, manual.sequence());
                assertEquals("1.0", manual.overs());
                assertEquals(26, manual.inningsRuns());
                assertEquals(6, manual.legalBalls());
                verifyEarlyInningsEnd(fan, match);
                assertTrue(simulatorControl.setAutomaticEnabled(match.getId(), true));
            } finally { c.sendClose(WebSocket.NORMAL_CLOSURE, "done").join(); }
        } finally {
            a.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
            if (!b.isOutputClosed()) b.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
        }
    }

    private void verifyAuthContracts(HttpClient client) throws Exception {
        URI signupUri = URI.create("http://127.0.0.1:" + port + "/api/auth/signup");
        String signupBody = "{\"email\":\"auth-integration@example.test\",\"password\":\"SafePass123\","
                + "\"name\":\"Integration Fan\",\"role\":\"ADMIN\"}";
        var signup = client.send(HttpRequest.newBuilder(signupUri).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(signupBody)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, signup.statusCode(), signup.body());
        JsonNode created = json.readTree(signup.body());
        assertEquals("FAN", created.path("user").path("role").asText(), "Signup must not accept ADMIN role assignment");
        assertFalse(signup.body().contains("passwordHash"), "Password hashes must not be returned");
        assertTrue(created.path("token").isTextual() && !created.path("token").asText().isBlank());

        URI loginUri = URI.create("http://127.0.0.1:" + port + "/api/auth/login");
        var validLogin = client.send(HttpRequest.newBuilder(loginUri).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"auth-integration@example.test\",\"password\":\"SafePass123\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, validLogin.statusCode(), validLogin.body());
        assertEquals("FAN", json.readTree(validLogin.body()).path("user").path("role").asText());
        var invalidLogin = client.send(HttpRequest.newBuilder(loginUri).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"auth-integration@example.test\",\"password\":\"WrongPass123\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, invalidLogin.statusCode());
    }

    private HttpResponse<String> postChat(HttpClient client, URI uri, String token, String text) throws Exception {
        return client.send(HttpRequest.newBuilder(uri).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(java.util.Map.of("text", text)))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private void verifyEarlyInningsEnd(User fan, com.krickbuzz.live.entity.Match match) {
        var wicket = new DeliveryOutcome(0, 1, ExtraType.WIDE, DismissalType.STUMPED);
        var scored = deliveries.recordManualDemo(wicket, null);
        assertEquals(2, scored.overNumber());
        var skipped = prediction(fan, match);
        skipped.setOverNumber(3);
        skipped = predictions.saveAndFlush(skipped);

        int remaining = 10 - scored.inningsWickets();
        for (int i = 0; i < remaining; i++) deliveries.recordManualDemo(wicket, null);

        var resolved = predictions.findById(skipped.getId()).orElseThrow();
        assertEquals(com.krickbuzz.live.entity.PredictionStatus.VOID, resolved.getStatus());
        assertEquals(0, resolved.getPointsAwarded());
        assertNotNull(resolved.getResolvedAt());

        var chase = deliveries.recordManualDemo(new DeliveryOutcome(0, 0, null, null), null);
        assertEquals(2, chase.innings());
        var firstInnings = matchFacts.verified(match.getId(), "How many runs were scored in innings 1?");
        assertEquals(1, firstInnings.innings());
        assertEquals(String.valueOf(scored.inningsRuns() + remaining), firstInnings.values().get("RUNS"));
    }

    private void benchmarkFiftyClients(HttpClient client, long cursor) throws Exception {
        List<Listener> listeners = new ArrayList<>();
        List<CompletableFuture<WebSocket>> pending = new ArrayList<>();
        List<WebSocket> sockets = new ArrayList<>();
        try {
            for (int i = 0; i < 50; i++) {
                Listener listener = new Listener();
                listeners.add(listener);
                pending.add(client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(20))
                        .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws?matchId=demo&since=" + cursor), listener));
            }
            for (var future : pending) sockets.add(future.get(30, TimeUnit.SECONDS));
            long started = System.nanoTime();
            long expected = deliveries.simulateDemo().sequence();
            long[] elapsed = new long[50];
            for (int i = 0; i < 50; i++) {
                assertEquals(expected, listeners.get(i).take(1).getFirst().path("sequence").asLong());
                elapsed[i] = TimeUnit.NANOSECONDS.toMillis(listeners.get(i).lastReceivedNanos - started);
            }
            java.util.Arrays.sort(elapsed);
            System.out.printf("50-client local delivery completion: p50=%dms p95=%dms max=%dms (includes simulation and collection)%n",
                    elapsed[24], elapsed[47], elapsed[49]);
            assertTrue(elapsed[49] <= 1000,
                    "Every 50-client delivery must be <= 1000ms, max was " + elapsed[49] + "ms");
        } finally {
            for (var socket : sockets) socket.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
            for (var future : pending) if (!future.isDone()) future.cancel(true);
        }
    }

    private Prediction prediction(User user, com.krickbuzz.live.entity.Match match) {
        Prediction prediction = new Prediction();
        prediction.setUser(user);
        prediction.setMatch(match);
        prediction.setType(PredictionType.OVER_RUNS);
        prediction.setPredictionValue("HIGH");
        prediction.setCycleNumber(1);
        prediction.setInningsNumber(1);
        prediction.setOverNumber(1);
        return prediction;
    }

    private void verifyAdminAuthorization(HttpClient client, User fan) throws Exception {
        User admin = new User();
        admin.setUsername("operator-fixture");
        admin.setEmail("operator-fixture@example.test");
        admin.setPasswordHash("test-fixture");
        admin.setRole(Role.ADMIN);
        admin = users.saveAndFlush(admin);
        URI controlUri = URI.create("http://127.0.0.1:" + port + "/api/admin/matches/demo/simulator");
        var anonymous = client.send(HttpRequest.newBuilder(controlUri).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, anonymous.statusCode());
        var fanRequest = HttpRequest.newBuilder(controlUri).header("Authorization", "Bearer " + jwtTokens.issue(fan)).GET().build();
        assertEquals(403, client.send(fanRequest, HttpResponse.BodyHandlers.ofString()).statusCode());
        var adminRequest = HttpRequest.newBuilder(controlUri).header("Authorization", "Bearer " + jwtTokens.issue(admin)).GET().build();
        assertEquals(200, client.send(adminRequest, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    private WebSocket connect(HttpClient client, Listener listener, long since) {
        return client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10))
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws?matchId=demo&since=" + since), listener).join();
    }

    private void assertSequences(List<JsonNode> events, int start, int end) {
        assertEquals(end - start + 1, events.size());
        for (int i = 0; i < events.size(); i++) {
            assertEquals("ball", events.get(i).path("type").asText());
            assertEquals(start + i, events.get(i).path("seq").asInt());
        }
    }

    class Listener implements WebSocket.Listener {
        final BlockingQueue<JsonNode> messages = new LinkedBlockingQueue<>();
        final StringBuilder buffer = new StringBuilder();
        volatile long lastReceivedNanos;
        @Override public void onOpen(WebSocket socket) { socket.request(1); }
        @Override public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                lastReceivedNanos = System.nanoTime();
                try { messages.add(json.readTree(buffer.toString())); }
                catch (Exception ex) { throw new CompletionException(ex); }
                buffer.setLength(0);
            }
            socket.request(1);
            return null;
        }
        List<JsonNode> take(int count) throws InterruptedException {
            List<JsonNode> result = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                JsonNode event = messages.poll(15, TimeUnit.SECONDS);
                assertNotNull(event, "Timed out waiting for delivery " + i);
                result.add(event);
            }
            return result;
        }
    }
}

