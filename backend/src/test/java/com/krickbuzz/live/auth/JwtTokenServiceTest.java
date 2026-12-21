package com.krickbuzz.live.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenServiceTest {
    @Test void issuesAndVerifiesSignedFanAndAdminTokens() {
        var jwt = new JwtTokenService("test-secret-that-is-long-enough-for-hmac-sha-256", Duration.ofHours(1), new ObjectMapper());
        User user = new User(); user.setId(UUID.randomUUID()); user.setEmail("fan@example.com");
        user.setUsername("fan"); user.setDisplayName("Fan Name"); user.setRole(Role.FAN);

        var principal = jwt.verify(jwt.issue(user));

        assertEquals(user.getId(), principal.id());
        assertEquals("fan@example.com", principal.email());
        assertEquals("Fan Name", principal.name());
        assertEquals(Role.FAN, principal.role());
    }

    @Test void rejectsChangedTokenClaims() {
        var jwt = new JwtTokenService("test-secret-that-is-long-enough-for-hmac-sha-256", Duration.ofHours(1), new ObjectMapper());
        User user = new User(); user.setId(UUID.randomUUID()); user.setEmail("admin@example.com");
        user.setUsername("admin"); user.setRole(Role.ADMIN);
        String token = jwt.issue(user);
        String[] sections = token.split("\\.");
        sections[1] = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"forged\",\"role\":\"ADMIN\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> jwt.verify(String.join(".", sections)));
    }
}
