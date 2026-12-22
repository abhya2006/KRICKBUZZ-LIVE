package com.krickbuzz.live.stream;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisDeliveryBus {
    static final String CHANNEL = "krickbuzz:delivery:v1";
    private final StringRedisTemplate redis;
    public RedisDeliveryBus(StringRedisTemplate redis) { this.redis = redis; }

    public void publish(DeliverySignal signal) {
        try { redis.convertAndSend(CHANNEL, signal.matchId() + ":" + signal.sequence()); }
        catch (RuntimeException ignored) { /* PostgreSQL reconciliation remains active. */ }
    }

}
