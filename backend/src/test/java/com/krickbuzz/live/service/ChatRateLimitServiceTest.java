package com.krickbuzz.live.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChatRateLimitServiceTest {
    @Test void acceptsFifthMessageWithinSlidingWindow() {
        var jdbc = new RecordingJdbc(4);
        new ChatRateLimitService(jdbc).consume(UUID.randomUUID());
        assertEquals(1, jdbc.eventWrites);
        assertEquals(1, jdbc.lockCalls);
    }

    @Test void rejectsSixthMessageAndDoesNotWriteAnotherEvent() {
        var jdbc = new RecordingJdbc(5);
        var error = assertThrows(ResponseStatusException.class,
                () -> new ChatRateLimitService(jdbc).consume(UUID.randomUUID()));
        assertEquals(429, error.getStatusCode().value());
        assertEquals(0, jdbc.eventWrites);
        assertEquals(1, jdbc.lockCalls);
    }

    private static final class RecordingJdbc extends JdbcTemplate {
        private final long count;
        private int eventWrites;
        private int lockCalls;
        private RecordingJdbc(long count) { this.count = count; }
        @Override public <T> T execute(ConnectionCallback<T> action) { lockCalls++; return null; }
        @Override public <T> T queryForObject(String sql, Class<T> requiredType, Object... args) {
            return requiredType.cast(count);
        }
        @Override public int update(String sql, Object... args) { eventWrites++; return 1; }
    }
}
