package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.service.ChatReadService;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.MatchNotFoundException;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Pushes committed chat messages promptly and periodically reconciles from PostgreSQL. */
@Component
public class ChatSocketHandler extends TextWebSocketHandler {
    private final DeliveryService matches;
    private final ChatReadService chat;
    private final ObjectMapper json;
    private final ConcurrentHashMap<String, Subscriber> subscribers = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    public ChatSocketHandler(DeliveryService matches, ChatReadService chat, ObjectMapper json) {
        this.matches = matches; this.chat = chat; this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        try {
            String id = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("matchId");
            if (id == null || id.isBlank()) throw new IllegalArgumentException();
            UUID matchId = matches.resolve(id).id();
            subscribers.put(session.getId(), new Subscriber(session, matchId));
            workers.submit(() -> dispatchMatch(matchId));
        } catch (IllegalArgumentException | MatchNotFoundException ex) { session.close(CloseStatus.BAD_DATA); }
    }

    @Scheduled(fixedDelay = 1000)
    public void dispatch() {
        var matchIds = new java.util.HashSet<UUID>();
        subscribers.values().forEach(subscriber -> matchIds.add(subscriber.matchId));
        matchIds.forEach(this::dispatchMatch);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommittedChat(ChatMessageSignal signal) {
        workers.submit(() -> dispatchMatch(signal.matchId()));
    }

    private void dispatchMatch(UUID matchId) {
        Map<UUID, List<Subscriber>> groups = new HashMap<>();
        subscribers.forEach((id, subscriber) -> {
            if (subscriber.matchId.equals(matchId)) {
                if (subscriber.busy.compareAndSet(false, true))
                    groups.computeIfAbsent(subscriber.matchId, ignored -> new ArrayList<>()).add(subscriber);
                else subscriber.pending.set(true);
            }
        });
        groups.forEach((groupMatchId, group) -> {
            workers.submit(() -> {
                try {
                    var current = chat.recent(matchId);
                    String payload = null;
                    for (Subscriber subscriber : group) {
                        try {
                            if (!subscriber.session.isOpen()) { subscribers.remove(subscriber.session.getId(), subscriber); continue; }
                            if (!current.equals(subscriber.last)) {
                                if (payload == null) payload = json.writeValueAsString(current);
                                subscriber.session.sendMessage(new TextMessage(payload));
                                subscriber.last = current;
                            }
                        } catch (Exception ex) { fail(subscriber); }
                    }
                } catch (Exception ex) {
                    group.forEach(this::fail);
                } finally {
                    group.forEach(s -> {
                        s.busy.set(false);
                        if (s.pending.getAndSet(false)) workers.submit(() -> dispatchMatch(s.matchId));
                    });
                }
            });
        });
    }

    private void fail(Subscriber subscriber) {
        subscribers.remove(subscriber.session.getId(), subscriber);
        try { subscriber.session.close(CloseStatus.SERVER_ERROR); } catch (IOException ignored) { }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) { subscribers.remove(session.getId()); }

    @PreDestroy
    public void shutdown() { workers.shutdownNow(); }

    private static final class Subscriber {
        final WebSocketSession session;
        final UUID matchId;
        final AtomicBoolean busy = new AtomicBoolean();
        final AtomicBoolean pending = new AtomicBoolean();
        List<ChatMessageDto> last;
        Subscriber(WebSocketSession session, UUID matchId) { this.session = session; this.matchId = matchId; }
    }
}
