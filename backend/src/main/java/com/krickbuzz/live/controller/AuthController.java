package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.AuthService;
import com.krickbuzz.live.auth.AuthPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import com.krickbuzz.live.service.AuthenticationRateLimitService;
import org.springframework.http.ResponseEntity;
import java.util.Map;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.Locale;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final AuthenticationRateLimitService rateLimits;
    public AuthController(AuthService auth, AuthenticationRateLimitService rateLimits) { this.auth = auth; this.rateLimits = rateLimits; }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request, HttpServletRequest servletRequest) {
        if (!rateLimits.tryConsume("signup-ip", servletRequest.getRemoteAddr(), 20, Duration.ofHours(1))
                || !rateLimits.tryConsume("signup-email", normalizeEmail(request.email()), 5, Duration.ofHours(1)))
            return rateLimited();
        try { return ResponseEntity.status(HttpStatus.CREATED).body(auth.signup(request.email(), request.password(), request.name())); }
        catch (ResponseStatusException ex) { return error(ex); }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        if (!rateLimits.tryConsume("login-ip", servletRequest.getRemoteAddr(), 60, Duration.ofMinutes(15))
                || !rateLimits.tryConsume("login-email", normalizeEmail(request.email()), 10, Duration.ofMinutes(15)))
            return rateLimited();
        try { return ResponseEntity.ok(auth.login(request.email(), request.password())); }
        catch (ResponseStatusException ex) { return error(ex); }
    }

    @GetMapping("/me")
    public AuthService.AuthUser currentUser(@AuthenticationPrincipal AuthPrincipal principal) {
        return new AuthService.AuthUser(principal.id(), principal.name(), principal.email(), principal.role());
    }

    private ResponseEntity<Map<String, String>> rateLimited() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", "Too many authentication attempts. Try again later."));
    }

    private ResponseEntity<Map<String, String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getReason() == null ? "Request rejected." : ex.getReason()));
    }

    private String normalizeEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }

    public record SignupRequest(@NotBlank @Email @Size(max = 255) String email,
                                @NotBlank @Size(min = 8, max = 72) String password,
                                @NotBlank @Size(min = 2, max = 100) String name) {}
    public record LoginRequest(@NotBlank @Email @Size(max = 255) String email,
                               @NotBlank @Size(min = 1, max = 72) String password) {}
}
