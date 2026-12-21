package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.MatchNotFoundException;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Every subscriber reads the committed database log using its own cursor. */
@Component
public class DeliverySocketHandler extends TextWebSocketHandler {
    private final DeliveryService deliveries;
    private final ObjectMapper json;
    private final ConcurrentHashMap<String, Subscriber> subscribers = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    public DeliverySocketHandler(DeliveryService deliveries, ObjectMapper json) {
        this.deliveries = deliveries;
        this.json = json;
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
        } catch (IllegalArgumentException | MatchNotFoundException ex) {
            session.close(CloseStatus.BAD_DATA);
        }
    }

    @Scheduled(fixedDelay = 200)
    public void dispatch() {
        subscribers.forEach((id, subscriber) -> {
            if (subscriber.busy.compareAndSet(false, true)) {
                workers.submit(() -> {
                    try {
                        if (!subscriber.session.isOpen()) { subscribers.remove(id, subscriber); return; }
                        for (DeliveryDto delivery : deliveries.readAfter(subscriber.match, subscriber.cursor)) {
                            subscriber.session.sendMessage(new TextMessage(json.writeValueAsString(delivery)));
                            subscriber.cursor = delivery.sequence();
                        }
                    } catch (Exception ex) {
                        subscribers.remove(id, subscriber);
                        try { subscriber.session.close(CloseStatus.SERVER_ERROR); } catch (IOException ignored) { }
                    } finally {
                        subscriber.busy.set(false);
                    }
                });
            }
        });
    }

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
        long cursor;

        Subscriber(WebSocketSession session, DeliveryService.MatchRef match, long cursor) {
            this.session = session;
            this.match = match;
            this.cursor = cursor;
        }
    }
}
