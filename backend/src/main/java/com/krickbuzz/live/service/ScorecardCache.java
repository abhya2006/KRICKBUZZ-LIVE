package com.krickbuzz.live.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.ScorecardDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Short-lived, sequence-versioned cache. PostgreSQL remains the source of truth. */
@Component
public class ScorecardCache {
    private static final Duration TTL = Duration.ofSeconds(10);
    private final ConcurrentHashMap<String, Entry> local = new ConcurrentHashMap<>();
    private final ObjectProvider<StringRedisTemplate> redis;
    private final ObjectMapper json;
    private final boolean enabled;
    private final AtomicLong retryAfter = new AtomicLong();
    private final Object[] locks = java.util.stream.IntStream.range(0, 64).mapToObj(i -> new Object()).toArray();
    private record Entry(ScorecardDto value, long expires) {}

    public ScorecardCache(ObjectProvider<StringRedisTemplate> redis, ObjectMapper json,
                          @Value("${app.redis.enabled:false}") boolean enabled) {
        this.redis = redis; this.json = json; this.enabled = enabled;
    }

    private String key(UUID match, long sequence) { return "krickbuzz:scorecard:v1:" + match + ":" + sequence; }

    /** Coalesces concurrent cache misses within this application instance. */
    public ScorecardDto getOrCompute(UUID match, long sequence, Supplier<ScorecardDto> calculate) {
        String key = key(match, sequence);
        synchronized (locks[Math.floorMod(key.hashCode(), locks.length)]) {
            ScorecardDto cached = get(match, sequence);
            if (cached != null) return cached;
            ScorecardDto value = calculate.get();
            put(match, sequence, value);
            return value;
        }
    }

    public ScorecardDto get(UUID match, long sequence) {
        String key = key(match, sequence);
        long now = System.currentTimeMillis();
        Entry entry = local.get(key);
        if (entry != null && entry.expires() > now) return entry.value();
        if (entry != null) local.remove(key, entry);
        if (enabled && now >= retryAfter.get()) {
            try {
                String value = redis.getObject().opsForValue().get(key);
                if (value != null) {
                    ScorecardDto card = json.readValue(value, ScorecardDto.class);
                    remember(key, card, now);
                    return card;
                }
            } catch (Exception ignored) { retryAfter.set(now + 5000); }
        }
        return null;
    }

    public void put(UUID match, long sequence, ScorecardDto card) {
        String key = key(match, sequence);
        long now = System.currentTimeMillis();
        remember(key, card, now);
        if (enabled && now >= retryAfter.get()) {
            try { redis.getObject().opsForValue().set(key, json.writeValueAsString(card), TTL); }
            catch (Exception ignored) { retryAfter.set(now + 5000); }
        }
    }

    private void remember(String key, ScorecardDto card, long now) {
        if (local.size() >= 512) local.clear();
        local.put(key, new Entry(card, now + TTL.toMillis()));
    }
}
