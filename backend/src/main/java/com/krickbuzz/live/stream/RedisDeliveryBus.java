package com.krickbuzz.live.stream;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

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

    @Configuration
    @ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
    static class ListenerConfig {
        @Bean
        RedisMessageListenerContainer deliveryListener(RedisConnectionFactory factory, ApplicationEventPublisher events) {
            var container = new RedisMessageListenerContainer();
            container.setConnectionFactory(factory);
            container.addMessageListener((message, pattern) -> {
                try {
                    String[] parts = new String(message.getBody(), StandardCharsets.UTF_8).split(":", 2);
                    long sequence = Long.parseLong(parts[1]);
                    if (sequence > 0) events.publishEvent(new DeliverySignalPublisher.LocalDeliverySignal(
                            UUID.fromString(parts[0]), sequence));
                } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) { }
            }, new ChannelTopic(CHANNEL));
            return container;
        }
    }
}
