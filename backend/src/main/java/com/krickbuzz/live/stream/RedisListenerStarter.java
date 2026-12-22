package com.krickbuzz.live.stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Starts the optional Redis listener outside application startup and retries safely. */
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisListenerStarter {
    private static final Logger log = LoggerFactory.getLogger(RedisListenerStarter.class);
    private final ObjectProvider<RedisMessageListenerContainer> containers;

    public RedisListenerStarter(ObjectProvider<RedisMessageListenerContainer> containers) {
        this.containers = containers;
    }

    @Scheduled(initialDelayString = "${app.redis.listener-initial-delay:15000}",
            fixedDelayString = "${app.redis.listener-retry-delay:15000}")
    public void startOrRetry() {
        RedisMessageListenerContainer container;
        try {
            container = containers.getObject();
            if (container.isRunning()) return;
            container.start();
        } catch (RuntimeException ex) {
            log.warn("Redis delivery fanout is unavailable; PostgreSQL replay remains active: {}",
                    ex.getClass().getSimpleName());
        }
    }
}
