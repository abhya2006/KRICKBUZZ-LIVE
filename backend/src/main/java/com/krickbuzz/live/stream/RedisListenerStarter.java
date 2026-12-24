package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Starts the optional Redis listener outside application startup and retries safely. */
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisListenerStarter {
    private static final Logger log = LoggerFactory.getLogger(RedisListenerStarter.class);
    private final RedisConnectionFactory factory;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private volatile RedisMessageListenerContainer container;

    public RedisListenerStarter(RedisConnectionFactory factory, ApplicationEventPublisher events, ObjectMapper json) {
        this.factory = factory;
        this.events = events;
        this.json = json;
    }

    @Scheduled(initialDelayString = "${app.redis.listener-initial-delay:15000}",
            fixedDelayString = "${app.redis.listener-retry-delay:15000}")
    public void startOrRetry() {
        try {
            RedisMessageListenerContainer listener = container;
            if (listener == null) {
                synchronized (this) {
                    listener = container;
                    if (listener == null) {
                        listener = createContainer();
                        container = listener;
                    }
                }
            }
            if (!listener.isRunning()) listener.start();
        } catch (RuntimeException ex) {
            log.warn("Redis delivery fanout is unavailable; PostgreSQL replay remains active: {}: {}",
                    ex.getClass().getSimpleName(), ex.getMessage());
            RedisMessageListenerContainer failed = container;
            container = null;
            if (failed != null) {
                destroyQuietly(failed);
            }
        }
    }

    RedisMessageListenerContainer createContainer() {
        var listener = new RedisMessageListenerContainer();
        listener.setConnectionFactory(factory);
        listener.setRecoveryInterval(5_000);
        listener.setMaxSubscriptionRegistrationWaitingTime(5_000);
        listener.addMessageListener((message, pattern) -> {
            try {
                DeliverySignal signal = json.readValue(new String(message.getBody(), StandardCharsets.UTF_8), DeliverySignal.class);
                if (signal.sequence() > 0) events.publishEvent(new DeliverySignalPublisher.LocalDeliverySignal(
                        signal.matchId(), signal.delivery()));
            } catch (Exception ignored) { }
        }, new ChannelTopic(RedisDeliveryBus.CHANNEL));
        // This container is deliberately not a Spring bean because starting it
        // during context refresh must never hold the HTTP server startup hostage.
        // Initialize its internal subscriber/executors before starting it manually.
        try {
            listener.afterPropertiesSet();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not initialize Redis message listener", ex);
        }
        return listener;
    }

    @PreDestroy
    public void stop() {
        RedisMessageListenerContainer listener = container;
        if (listener != null) destroyQuietly(listener);
    }

    private void destroyQuietly(RedisMessageListenerContainer listener) {
        try {
            listener.destroy();
        } catch (Exception ex) {
            log.debug("Redis listener cleanup failed: {}", ex.getMessage());
        }
    }
}
