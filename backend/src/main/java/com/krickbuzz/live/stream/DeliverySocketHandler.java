package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.MatchNotFoundException;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Subscribers at the same cursor share a database read and serialized payloads. */
@Component
public class DeliverySocketHandler extends TextWebSocketHandler {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DeliverySocketHandler.class);
    private final DeliveryService deliveries;
    private final ObjectMapper json;
    private final ConcurrentHashMap<String, Subscriber> subscribers = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final Counter deliveriesSent;
    private final Timer deliveryLag;

    public DeliverySocketHandler(DeliveryService deliveries, ObjectMapper json, MeterRegistry meters) {
        this.deliveries = deliveries;
        this.json = json;
        this.deliveriesSent = Counter.builder("krickbuzz.websocket.deliveries.sent")
                .description("Ball messages sent to WebSocket subscribers").register(meters);
        this.deliveryLag = Timer.builder("krickbuzz.websocket.delivery.lag")
                .description("Time from persisted ball timestamp to WebSocket send")
                .publishPercentileHistogram().register(meters);
        Gauge.builder("krickbuzz.websocket.connections.active", subscribers, Map::size)
                .description("Currently connected ball-feed WebSocket clients").register(meters);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        try {
            var query = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams();
            String id = query.getFirst("matchId");
            long since = Long.parseLong(query.getFirst("since") == null ? "0" : query.getFirst("since"));
            if (id == null || id.isBlank() || since < 0) throw new IllegalArgumentException();
            var match = deliveries.resolve(id);
            subscribers.put(session.getId(), new Subscriber(session, match, since));
            workers.submit(() -> reconcile(match));
        } catch (IllegalArgumentException | MatchNotFoundException ex) {
            session.close(CloseStatus.BAD_DATA);
        }
    }

    /** Periodic database reconciliation also covers missed Redis notifications. */
    @Scheduled(fixedDelay = 1000)
    public void dispatch() {
        var matches = new HashSet<DeliveryService.MatchRef>();
        subscribers.values().forEach(s -> matches.add(s.match));
        matches.forEach(this::reconcile);
    }

    private void reconcile(DeliveryService.MatchRef match) {
        try { dispatchThrough(match.id(), deliveries.latestSequence(match)); }
        catch (RuntimeException ignored) { /* Retry on the next reconciliation. */ }
    }

    @EventListener
    public void onSignal(DeliverySignalPublisher.LocalDeliverySignal signal) {
        log.debug("Delivery wake-up match={} sequence={}", signal.matchId(), signal.sequence());
        workers.submit(() -> dispatchLive(signal));
    }

    /** Directly sends the committed DTO when the cursor is contiguous; PostgreSQL repairs gaps. */
    private void dispatchLive(DeliverySignalPublisher.LocalDeliverySignal signal) {
        DeliveryDto delivery = signal.delivery();
        var match = new DeliveryService.MatchRef(signal.matchId(), delivery.matchId());
        Map<Cursor, List<Subscriber>> direct = new HashMap<>();
        List<Subscriber> replay = new ArrayList<>();
        for (Subscriber subscriber : subscribers.values()) {
            if (!subscriber.match.id().equals(match.id())) continue;
            subscriber.signaledHead.accumulateAndGet(delivery.sequence(), Math::max);
            if (subscriber.cursor >= delivery.sequence()) continue;
            if (subscriber.cursor + 1 == delivery.sequence() && subscriber.busy.compareAndSet(false, true)) {
                direct.computeIfAbsent(new Cursor(subscriber.match, subscriber.cursor), ignored -> new ArrayList<>())
                        .add(subscriber);
            } else if (subscriber.cursor + 1 != delivery.sequence() && !subscriber.busy.get()) {
                replay.add(subscriber);
            }
        }
        try {
            TextMessage message = new TextMessage(json.writeValueAsString(delivery));
            for (List<Subscriber> group : direct.values())
                for (Subscriber subscriber : group)
                    workers.submit(() -> send(subscriber, List.of(delivery), List.of(message), delivery.sequence()));
        } catch (Exception ex) {
            direct.values().forEach(group -> group.forEach(this::fail));
        }
        if (!replay.isEmpty()) workers.submit(() -> dispatchThrough(match.id(), delivery.sequence()));
    }

    private void dispatchThrough(UUID matchId, long head) {
        Map<Cursor, List<Subscriber>> groups = new HashMap<>();
        subscribers.forEach((id, subscriber) -> {
            if (subscriber.match.id().equals(matchId) && subscriber.cursor < head && subscriber.busy.compareAndSet(false, true)) {
                groups.computeIfAbsent(new Cursor(subscriber.match, subscriber.cursor), ignored -> new ArrayList<>())
                        .add(subscriber);
            }
        });
        groups.forEach((cursor, group) -> workers.submit(() -> {
            try {
                List<DeliveryDto> balls = deliveries.readAfter(cursor.match(), cursor.sequence());
                if (log.isDebugEnabled() && !balls.isEmpty())
                    log.debug("Dispatch sequence={} subscribers={} ageMs={}", balls.getLast().sequence(), group.size(),
                            java.time.Duration.between(balls.getLast().createdAt(), java.time.Instant.now()).toMillis());
                List<TextMessage> messages = new ArrayList<>(balls.size());
                for (DeliveryDto ball : balls) messages.add(new TextMessage(json.writeValueAsString(ball)));
                for (Subscriber subscriber : group) workers.submit(() -> send(subscriber, balls, messages, head));
            } catch (Exception ex) {
                group.forEach(this::fail);
            }
        }));
    }

    private void send(Subscriber subscriber, List<DeliveryDto> balls, List<TextMessage> messages, long head) {
        try {
            if (!subscriber.session.isOpen()) return;
            for (int i = 0; i < balls.size(); i++) {
                subscriber.session.sendMessage(messages.get(i));
                var createdAt = balls.get(i).createdAt();
                if (createdAt != null) {
                    var lag = java.time.Duration.between(createdAt, java.time.Instant.now());
                    if (!lag.isNegative()) deliveryLag.record(lag);
                }
                deliveriesSent.increment();
                subscriber.cursor = balls.get(i).sequence();
            }
        } catch (Exception ex) {
            fail(subscriber);
        } finally {
            subscriber.busy.set(false);
            long latestKnown = Math.max(head, subscriber.signaledHead.get());
            if (!balls.isEmpty() && subscriber.cursor < latestKnown && subscriber.session.isOpen())
                workers.submit(() -> dispatchThrough(subscriber.match.id(), latestKnown));
        }
    }

    private void fail(Subscriber subscriber) {
        subscribers.remove(subscriber.session.getId(), subscriber);
        try { subscriber.session.close(CloseStatus.SERVER_ERROR); } catch (IOException ignored) { }
        subscriber.busy.set(false);
    }

    private record Cursor(DeliveryService.MatchRef match, long sequence) { }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        subscribers.remove(session.getId());
    }

    @PreDestroy
    public void shutdown() { workers.shutdownNow(); }

    private static final class Subscriber {
        final WebSocketSession session;
        final DeliveryService.MatchRef match;
        final AtomicBoolean busy = new AtomicBoolean();
        final AtomicLong signaledHead;
        volatile long cursor;

        Subscriber(WebSocketSession session, DeliveryService.MatchRef match, long cursor) {
            this.session = session;
            this.match = match;
            this.cursor = cursor;
            this.signaledHead = new AtomicLong(cursor);
        }
    }
}
