package com.krickbuzz.live;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies the backend's real OAuth redirect wiring without contacting Google. */
@EnabledIfEnvironmentVariable(named = "RUN_OAUTH_CONFIG_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.simulator.enabled=false",
        "app.jwt.secret=oauth-config-test-secret-key-at-least-32-bytes",
        "app.oauth.google.client-id=test-client-id.apps.googleusercontent.com",
        "app.oauth.google.client-secret=test-client-secret",
        "app.oauth.google.redirect-uri=http://127.0.0.1:8080/login/oauth2/code/google"
})
class GoogleOAuthFlowIntegrationTest {
    @LocalServerPort int port;

    @Test
    void authorizationStartRedirectsToGoogleWithStateAndConfiguredCallback() throws Exception {
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/oauth2/authorization/google"))
                .GET().build(), HttpResponse.BodyHandlers.ofString());

        assertEquals(302, response.statusCode());
        String location = response.headers().firstValue("Location").orElseThrow();
        assertTrue(location.startsWith("https://accounts.google.com/o/oauth2/v2/auth?"));
        assertTrue(location.contains("client_id=test-client-id.apps.googleusercontent.com"));
        assertTrue(URLDecoder.decode(location, StandardCharsets.UTF_8)
                .contains("redirect_uri=http://127.0.0.1:8080/login/oauth2/code/google"), location);
        assertTrue(location.contains("state="));
        assertTrue(response.headers().firstValue("Set-Cookie").isPresent(), "OAuth state must be persisted for callback validation");
    }
}
