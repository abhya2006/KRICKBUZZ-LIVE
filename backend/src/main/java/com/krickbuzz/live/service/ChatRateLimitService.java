package com.krickbuzz.live.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

/** PostgreSQL-backed sliding ten-second windows coordinate limits across API instances. */
@Service
public class ChatRateLimitService {
    private final JdbcTemplate jdbc;
    public ChatRateLimitService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void consume(UUID userId) {
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (var lock = connection.prepareStatement("select pg_advisory_xact_lock(hashtextextended(?, 0))")) {
                lock.setString(1, userId.toString()); lock.execute();
            }
            return null;
        });
        Long count = jdbc.queryForObject("select count(*) from chat_rate_limit_events " +
                "where user_id = ? and created_at > clock_timestamp() - interval '10 seconds'", Long.class, userId);
        if (count != null && count >= 5) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Chat limit reached. You can send at most 5 messages every 10 seconds.");
        jdbc.update("insert into chat_rate_limit_events(user_id) values (?)", userId);
    }

    @Scheduled(fixedDelay = 3_600_000)
    @Transactional
    public void cleanExpiredWindows() { jdbc.update("delete from chat_rate_limit_events where created_at < now() - interval '1 hour'"); }
}
