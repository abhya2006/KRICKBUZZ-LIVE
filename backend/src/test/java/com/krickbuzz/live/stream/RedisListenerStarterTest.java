package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

class RedisListenerStarterTest {
    @Test
    void manuallyCreatedContainerIsInitializedBeforeItStarts() throws Exception {
        var starter = new RedisListenerStarter(mock(RedisConnectionFactory.class),
                mock(ApplicationEventPublisher.class), new ObjectMapper().findAndRegisterModules());
        var container = starter.createContainer();
        try {
            assertNotNull(container);
        } finally {
            container.destroy();
        }
    }
}
