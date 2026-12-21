package com.krickbuzz.live.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.auth.JwtTokenService;
import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    @Test void signupAlwaysCreatesFanAndReturnsBearerCompatibleJwt() {
        UserRepository users = fakeUsers();
        var passwords = new BCryptPasswordEncoder(4);
        var tokens = new JwtTokenService("test-secret-that-is-long-enough-for-hmac-sha-256", Duration.ofHours(1), new ObjectMapper());
        var service = new AuthService(users, passwords, tokens);

        var response = service.signup("Fan@Example.com", "strong-password-123", "Test Fan");
        var principal = tokens.verify(response.token());

        assertEquals("fan@example.com", response.user().email());
        assertEquals("Test Fan", response.user().name());
        assertEquals(Role.FAN, response.user().role());
        assertEquals(Role.FAN, principal.role());
        assertTrue(passwords.matches("strong-password-123", users.findByEmailIgnoreCase("fan@example.com").orElseThrow().getPasswordHash()));
    }

    @Test void invalidLoginDoesNotIssueToken() {
        UserRepository users = fakeUsers();
        var service = new AuthService(users, new BCryptPasswordEncoder(4),
                new JwtTokenService("test-secret-that-is-long-enough-for-hmac-sha-256", Duration.ofHours(1), new ObjectMapper()));
        var error = assertThrows(ResponseStatusException.class, () -> service.login("fan@example.com", "wrong-password"));
        assertEquals(401, error.getStatusCode().value());
    }

    private UserRepository fakeUsers() {
        AtomicReference<User> stored = new AtomicReference<>();
        return (UserRepository) java.lang.reflect.Proxy.newProxyInstance(UserRepository.class.getClassLoader(),
                new Class<?>[]{UserRepository.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "existsByEmailIgnoreCase" -> stored.get() != null && stored.get().getEmail().equalsIgnoreCase((String) args[0]);
                    case "saveAndFlush" -> { User user = (User) args[0]; if (user.getId() == null) user.setId(UUID.randomUUID()); stored.set(user); yield user; }
                    case "findByEmailIgnoreCase" -> {
                        User user = stored.get();
                        yield user != null && user.getEmail().equalsIgnoreCase((String) args[0]) ? Optional.of(user) : Optional.empty();
                    }
                    case "toString" -> "fake user repository";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
