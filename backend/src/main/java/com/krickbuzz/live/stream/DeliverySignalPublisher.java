package com.krickbuzz.live.stream;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Component
public class DeliverySignalPublisher {
    private final ApplicationEventPublisher events;
    private final ObjectProvider<RedisDeliveryBus> redis;
    // Redis delays never hold up the simulator. Reconciliation covers dropped hints.
    private final ThreadPoolExecutor outbound = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1024), new ThreadPoolExecutor.DiscardPolicy());

    public DeliverySignalPublisher(ApplicationEventPublisher events, ObjectProvider<RedisDeliveryBus> redis) {
        this.events = events; this.redis = redis;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void committed(DeliverySignal signal) {
        org.slf4j.LoggerFactory.getLogger(DeliverySignalPublisher.class)
                .debug("Committed delivery match={} sequence={}", signal.matchId(), signal.sequence());
        events.publishEvent(new LocalDeliverySignal(signal.matchId(), signal.delivery()));
        RedisDeliveryBus bus = redis.getIfAvailable();
        if (bus != null) outbound.execute(() -> bus.publish(signal));
    }

    @PreDestroy
    public void shutdown() { outbound.shutdownNow(); }

    /** Local signal avoids feeding received Redis messages back into Redis. */
    public record LocalDeliverySignal(java.util.UUID matchId, com.krickbuzz.live.dto.DeliveryDto delivery) {
        public long sequence() { return delivery.sequence(); }
    }
}
