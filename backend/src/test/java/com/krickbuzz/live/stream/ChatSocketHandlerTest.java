package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.entity.MessageType;
import com.krickbuzz.live.service.ChatReadService;
import com.krickbuzz.live.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatSocketHandlerTest {
    @Test
    void sendsInitialSnapshotThenOnlyOrderedNewMessagesWithoutDuplicates() throws Exception {
        UUID matchId = UUID.randomUUID();
        UUID fanId = UUID.randomUUID();
        ChatMessageDto first = message(UUID.randomUUID(), matchId, fanId, "first", "2026-12-25T10:00:00Z");
        ChatMessageDto second = message(UUID.randomUUID(), matchId, fanId, "second", "2026-12-25T10:00:01Z");
        DeliveryService matches = mock(DeliveryService.class);
        ChatReadService chat = mock(ChatReadService.class);
        when(matches.resolve("demo")).thenReturn(new DeliveryService.MatchRef(matchId, "demo"));
        when(chat.recent(matchId)).thenReturn(List.of(), List.of(first), List.of(first, second));

        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("fan-1");
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/chat?matchId=demo"));
        when(session.isOpen()).thenReturn(true);
        List<String> frames = new CopyOnWriteArrayList<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            frames.add(((TextMessage) invocation.getArgument(0)).getPayload());
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        ChatSocketHandler handler = new ChatSocketHandler(matches, chat, new ObjectMapper().findAndRegisterModules());
        try {
            handler.afterConnectionEstablished(session);
            awaitSize(frames, 1);
            assertEquals(0, new ObjectMapper().readTree(frames.get(0)).size());

            handler.onCommittedChat(new ChatMessageSignal(matchId));
            awaitSize(frames, 2);
            JsonNode firstDelta = new ObjectMapper().readTree(frames.get(1));
            assertEquals(1, firstDelta.size());
            assertEquals(first.id().toString(), firstDelta.get(0).path("id").asText());

            handler.onCommittedChat(new ChatMessageSignal(matchId));
            awaitSize(frames, 3);
            JsonNode secondDelta = new ObjectMapper().readTree(frames.get(2));
            assertEquals(1, secondDelta.size());
            assertEquals(second.id().toString(), secondDelta.get(0).path("id").asText());
            TimeUnit.MILLISECONDS.sleep(100);
            assertEquals(3, frames.size(), "reconciliation of unchanged rows must not duplicate chat messages");
        } finally {
            handler.afterConnectionClosed(session, org.springframework.web.socket.CloseStatus.NORMAL);
            handler.shutdown();
        }
    }

    private static void awaitSize(List<String> frames, int expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (frames.size() < expected && System.nanoTime() < deadline) TimeUnit.MILLISECONDS.sleep(5);
        assertEquals(expected, frames.size(), "websocket frame did not arrive");
    }

    private static ChatMessageDto message(UUID id, UUID matchId, UUID userId, String content, String createdAt) {
        return new ChatMessageDto(id, matchId, userId, "Fan", content, MessageType.TEXT,
                Instant.parse(createdAt));
    }
}
