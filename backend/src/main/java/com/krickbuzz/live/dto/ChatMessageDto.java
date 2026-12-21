package com.krickbuzz.live.dto;

import com.krickbuzz.live.entity.ChatMessage;
import com.krickbuzz.live.entity.MessageType;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageDto(
        UUID id,
        UUID matchId,
        UUID userId,
        String username,
        String content,
        MessageType messageType,
        Instant createdAt
) {
    public static ChatMessageDto from(ChatMessage message) {
        return new ChatMessageDto(
                message.getId(),
                message.getMatch() != null ? message.getMatch().getId() : null,
                message.getUser().getId(),
                message.getUser().getDisplayName() == null || message.getUser().getDisplayName().isBlank()
                        ? message.getUser().getUsername() : message.getUser().getDisplayName(),
                message.getContent(),
                message.getMessageType(),
                message.getCreatedAt()
        );
    }
}
