package com.krickbuzz.live.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.nio.charset.StandardCharsets;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.HexFormat;

/** Shared, database-coordinated auth throttle. Raw emails and IPs are never persisted. */
@Service
public class AuthenticationRateLimitService {
    private final JdbcTemplate jdbc;
    private final byte[] privacyKey;

    public AuthenticationRateLimitService(JdbcTemplate jdbc, @Value("${app.jwt.secret}") String privacyKey) {
        this.jdbc = jdbc;
        this.privacyKey = privacyKey.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryConsume(String scope, String identity, int maximum, Duration window) {
        if (scope == null || !scope.matches("[a-z-]{2,24}") || identity == null || identity.isBlank()
                || identity.length() > 512 || maximum < 1 || maximum > 100 || window.isNegative() || window.isZero()
                || window.compareTo(Duration.ofDays(1)) > 0)
            throw new IllegalArgumentException("Invalid rate-limit configuration");
        String digest = digest(scope + ":" + identity);
        jdbc.query("select pg_advisory_xact_lock(hashtextextended(?, 0))", rs -> null, digest);
        Long count = jdbc.queryForObject("select count(*) from request_rate_limit_events "
                + "where identity_hash = ? and created_at > clock_timestamp() - (? * interval '1 second')",
                Long.class, digest, window.toMillis() / 1000.0);
        if (count != null && count >= maximum) return false;
        jdbc.update("insert into request_rate_limit_events(identity_hash) values (?)", digest);
        return true;
    }

    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public void cleanExpiredEvents() {
        jdbc.update("delete from request_rate_limit_events where created_at < now() - interval '24 hours'");
    }

    private String digest(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(privacyKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException("HMAC-SHA-256 is unavailable", ex); }
    }
}
