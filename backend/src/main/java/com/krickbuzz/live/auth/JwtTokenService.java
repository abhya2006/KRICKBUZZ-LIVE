package com.krickbuzz.live.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.entity.Role;
import com.krickbuzz.live.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtTokenService {
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private final byte[] secret;
    private final Duration ttl;
    private final ObjectMapper json;

    public JwtTokenService(@Value("${app.jwt.secret}") String secret,
                           @Value("${app.jwt.ttl:PT2H}") Duration ttl, ObjectMapper json) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        if (this.secret.length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        if (ttl.isNegative() || ttl.isZero() || ttl.compareTo(Duration.ofDays(1)) > 0)
            throw new IllegalArgumentException("JWT_TTL must be between 1 second and 24 hours");
        this.ttl = ttl;
        this.json = json;
    }

    public String issue(User user) {
        Instant now = Instant.now();
        try {
            String header = ENCODER.encodeToString(json.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
            String payload = ENCODER.encodeToString(json.writeValueAsBytes(Map.of(
                    "sub", user.getId().toString(), "email", user.getEmail(), "name", displayName(user),
                    "role", user.getRole().name(), "iat", now.getEpochSecond(), "exp", now.plus(ttl).getEpochSecond())));
            String signingInput = header + "." + payload;
            return signingInput + "." + ENCODER.encodeToString(sign(signingInput));
        } catch (Exception ex) { throw new IllegalStateException("Could not issue authentication token", ex); }
    }

    public AuthPrincipal verify(String token) {
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3) throw new IllegalArgumentException("Invalid token");
            String signingInput = parts[0] + "." + parts[1];
            if (!java.security.MessageDigest.isEqual(sign(signingInput), DECODER.decode(parts[2])))
                throw new IllegalArgumentException("Invalid signature");
            var header = json.readTree(DECODER.decode(parts[0]));
            var claims = json.readTree(DECODER.decode(parts[1]));
            long expires = claims.path("exp").asLong(0);
            if (!"HS256".equals(header.path("alg").asText()) || expires <= Instant.now().getEpochSecond())
                throw new IllegalArgumentException("Expired or unsupported token");
            UUID userId = UUID.fromString(claims.path("sub").asText());
            Role role = Role.valueOf(claims.path("role").asText());
            return new AuthPrincipal(userId, claims.path("email").asText(), claims.path("name").asText(), role);
        } catch (Exception ex) { throw new IllegalArgumentException("Invalid or expired bearer token", ex); }
    }

    private byte[] sign(String input) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(input.getBytes(StandardCharsets.US_ASCII));
    }

    private String displayName(User user) {
        return user.getDisplayName() == null || user.getDisplayName().isBlank() ? user.getUsername() : user.getDisplayName();
    }
}
