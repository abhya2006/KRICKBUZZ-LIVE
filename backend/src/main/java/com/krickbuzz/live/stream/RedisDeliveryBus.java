package com.krickbuzz.live.stream;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisDeliveryBus {
    static final String CHANNEL = "krickbuzz:delivery:v1";
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    public RedisDeliveryBus(StringRedisTemplate redis, ObjectMapper json) { this.redis = redis; this.json = json; }

    public void publish(DeliverySignal signal) {
        try { redis.convertAndSend(CHANNEL, json.writeValueAsString(signal)); }
        catch (JsonProcessingException | RuntimeException ignored) { /* PostgreSQL reconciliation remains active. */ }
    }

}
