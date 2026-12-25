package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.service.ChatReadService;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.MatchNotFoundException;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Shares one database snapshot per match and sends only new chat rows to connected fans. */
@Component
public class ChatSocketHandler extends TextWebSocketHandler {
    private static final int RECENT_LIMIT = 50;
    private static final int MAX_QUEUED_FRAMES = 16;

    private final DeliveryService matches;
    private final ChatReadService chat;
    private final ObjectMapper json;
    private final ConcurrentHashMap<String, Subscriber> subscribers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, MatchDispatch> matchDispatches = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    public ChatSocketHandler(DeliveryService matches, ChatReadService chat, ObjectMapper json) {
        this.matches = matches;
        this.chat = chat;
        this.json = json;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        try {
            String id = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("matchId");
            if (id == null || id.isBlank()) throw new IllegalArgumentException();
            UUID matchId = matches.resolve(id).id();
            subscribers.put(session.getId(), new Subscriber(session, matchId));
            dispatchMatch(matchId);
        } catch (IllegalArgumentException | MatchNotFoundException ex) {
            session.close(CloseStatus.BAD_DATA);
        }
    }

    /** PostgreSQL reconciliation also catches commits made by another application instance. */
    @Scheduled(fixedDelay = 1000)
    public void dispatch() {
        subscribers.values().stream().map(subscriber -> subscriber.matchId).distinct().forEach(this::dispatchMatch);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommittedChat(ChatMessageSignal signal) {
        dispatchMatch(signal.matchId());
    }

    /** Coalesces event bursts so one match never starts overlapping replay queries. */
    private void dispatchMatch(UUID matchId) {
        MatchDispatch dispatch = matchDispatches.computeIfAbsent(matchId, ignored -> new MatchDispatch());
        dispatch.pending.set(true);
        startDrain(matchId, dispatch);
    }

    private void startDrain(UUID matchId, MatchDispatch dispatch) {
        if (!dispatch.running.compareAndSet(false, true)) return;
        workers.submit(() -> {
            try {
                while (dispatch.pending.getAndSet(false)) publishSnapshot(matchId);
            } catch (Exception ignored) {
                // A later committed event or the periodic reconciliation retries the database read.
            } finally {
                dispatch.running.set(false);
                if (dispatch.pending.get()) startDrain(matchId, dispatch);
                else if (subscribers.values().stream().noneMatch(s -> s.matchId.equals(matchId)))
                    matchDispatches.remove(matchId, dispatch);
            }
        });
    }

    private void publishSnapshot(UUID matchId) throws Exception {
        List<ChatMessageDto> current = chat.recent(matchId);
        String fullSnapshot = null;
        for (Subscriber subscriber : subscribers.values()) {
            if (!subscriber.matchId.equals(matchId) || !subscriber.session.isOpen()) continue;
            List<ChatMessageDto> outbound;
            boolean sendFrame = false;
            synchronized (subscriber.stateLock) {
                if (!subscriber.initialized) {
                    outbound = current;
                    subscriber.initialized = true;
                    remember(subscriber, current);
                    sendFrame = true;
                } else {
                    int lastIndex = indexOf(current, subscriber.lastId);
                    if (subscriber.lastId != null && lastIndex < 0 && !current.isEmpty()
                            && current.getLast().createdAt().isAfter(subscriber.lastCreatedAt)) {
                        // The fan fell behind the retained 50-message window; resync to the latest window.
                        outbound = current;
                        subscriber.seenIds.clear();
                        remember(subscriber, current);
                        sendFrame = true;
                    } else {
                        outbound = new ArrayList<>();
                        for (ChatMessageDto message : current) {
                            if (subscriber.seenIds.add(message.id())) outbound.add(message);
                        }
                        remember(subscriber, outbound);
                        sendFrame = !outbound.isEmpty();
                    }
                }
            }
            if (!sendFrame) continue;
            if (outbound == current) {
                if (fullSnapshot == null) fullSnapshot = json.writeValueAsString(outbound);
                enqueue(subscriber, fullSnapshot);
            } else enqueue(subscriber, json.writeValueAsString(outbound));
        }
    }

    private static int indexOf(List<ChatMessageDto> messages, UUID id) {
        if (id == null) return -1;
        for (int i = 0; i < messages.size(); i++) if (messages.get(i).id().equals(id)) return i;
        return -1;
    }

    private static void remember(Subscriber subscriber, List<ChatMessageDto> messages) {
        for (ChatMessageDto message : messages) {
            subscriber.lastId = message.id();
            subscriber.lastCreatedAt = message.createdAt();
            subscriber.seenIds.add(message.id());
        }
        while (subscriber.seenIds.size() > RECENT_LIMIT) {
            subscriber.seenIds.remove(subscriber.seenIds.iterator().next());
        }
    }

    /** Each session has a bounded, single-writer queue; a slow fan is disconnected for replay. */
    private void enqueue(Subscriber subscriber, String payload) {
        boolean start = false;
        synchronized (subscriber.queue) {
            if (subscriber.queue.size() >= MAX_QUEUED_FRAMES) {
                fail(subscriber);
                return;
            }
            subscriber.queue.addLast(payload);
            if (!subscriber.writerRunning) {
                subscriber.writerRunning = true;
                start = true;
            }
        }
        if (start) workers.submit(() -> drainSession(subscriber));
    }

    private void drainSession(Subscriber subscriber) {
        try {
            while (true) {
                String payload;
                synchronized (subscriber.queue) {
                    if (!subscriber.session.isOpen()) {
                        subscriber.writerRunning = false;
                        subscriber.queue.clear();
                        return;
                    }
                    payload = subscriber.queue.pollFirst();
                    if (payload == null) {
                        subscriber.writerRunning = false;
                        return;
                    }
                }
                subscriber.session.sendMessage(new TextMessage(payload));
            }
        } catch (Exception ex) {
            synchronized (subscriber.queue) {
                subscriber.writerRunning = false;
                subscriber.queue.clear();
            }
            fail(subscriber);
        }
    }

    private void fail(Subscriber subscriber) {
        subscribers.remove(subscriber.session.getId(), subscriber);
        try { subscriber.session.close(CloseStatus.SESSION_NOT_RELIABLE); } catch (IOException ignored) { }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        subscribers.remove(session.getId());
    }

    @PreDestroy
    public void shutdown() {
        workers.shutdownNow();
    }

    private static final class MatchDispatch {
        final AtomicBoolean running = new AtomicBoolean();
        final AtomicBoolean pending = new AtomicBoolean();
    }

    private static final class Subscriber {
        final WebSocketSession session;
        final UUID matchId;
        final Object stateLock = new Object();
        final Set<UUID> seenIds = new HashSet<>();
        final ArrayDeque<String> queue = new ArrayDeque<>();
        UUID lastId;
        java.time.Instant lastCreatedAt;
        boolean initialized;
        boolean writerRunning;

        Subscriber(WebSocketSession session, UUID matchId) {
            this.session = session;
            this.matchId = matchId;
        }
    }
}
