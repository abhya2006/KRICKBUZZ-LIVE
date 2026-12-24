package com.krickbuzz.live.service;

import com.krickbuzz.live.auth.JwtTokenService;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GoogleAuthServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final JwtTokenService tokens = mock(JwtTokenService.class);
    private final AuthService auth = new AuthService(users, passwords, tokens);

    @Test
    void createsVerifiedGoogleIdentityAsFan() {
        when(users.findByAuthProviderAndProviderSubject("GOOGLE", "google-123")).thenReturn(Optional.empty());
        when(users.findByEmailIgnoreCase("fan@example.com")).thenReturn(Optional.empty());
        when(passwords.encode(any())).thenReturn("unusable-random-password-hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> {
            User saved = call.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(tokens.issue(any(User.class))).thenReturn("signed-app-jwt");

        AuthService.AuthResponse result = auth.loginWithGoogle("google-123", "Fan@Example.com", true, "Fan Name");

        assertThat(result.token()).isEqualTo("signed-app-jwt");
        assertThat(result.user().role()).isEqualTo(com.krickbuzz.live.entity.Role.FAN);
        verify(users).saveAndFlush(argThat(user -> user.getEmail().equals("fan@example.com")
                && user.getAuthProvider().equals("GOOGLE") && user.getProviderSubject().equals("google-123")));
    }

    @Test
    void rejectsUnverifiedGoogleEmail() {
        assertThatThrownBy(() -> auth.loginWithGoogle("google-123", "fan@example.com", false, "Fan Name"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        verifyNoInteractions(users);
    }

    @Test
    void reusesExistingGoogleIdentity() {
        User existing = new User();
        existing.setId(UUID.randomUUID());
        existing.setEmail("fan@example.com");
        existing.setUsername("fan_12345678");
        existing.setDisplayName("Fan Name");
        existing.setAuthProvider("GOOGLE");
        existing.setProviderSubject("google-123");
        when(users.findByAuthProviderAndProviderSubject("GOOGLE", "google-123")).thenReturn(Optional.of(existing));
        when(tokens.issue(existing)).thenReturn("signed-app-jwt");

        assertThat(auth.loginWithGoogle("google-123", "fan@example.com", true, "Fan Name").user().id()).isEqualTo(existing.getId());
        verify(users).saveAndFlush(existing);
    }
}
