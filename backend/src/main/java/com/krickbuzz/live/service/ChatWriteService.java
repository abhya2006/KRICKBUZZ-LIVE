package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.entity.ChatMessage;
import com.krickbuzz.live.entity.MessageType;
import com.krickbuzz.live.repository.ChatMessageRepository;
import com.krickbuzz.live.repository.MatchRepository;
import com.krickbuzz.live.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class ChatWriteService {
    private final ChatMessageRepository messages;
    private final MatchRepository matches;
    private final UserRepository users;
    private final ChatRateLimitService rateLimit;
    private final ChatModerationService moderation;

    public ChatWriteService(ChatMessageRepository messages, MatchRepository matches, UserRepository users,
                            ChatRateLimitService rateLimit, ChatModerationService moderation) {
        this.messages = messages; this.matches = matches; this.users = users;
        this.rateLimit = rateLimit; this.moderation = moderation;
    }

    public ChatMessageDto post(UUID matchId, UUID userId, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chat message cannot be empty.");
        if (text.length() > 300) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chat message must be 300 characters or fewer.");
        var match = matches.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found."));
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account no longer exists."));
        rateLimit.consume(userId);
        moderation.requireAllowed(text);
        return persist(user, match, text);
    }

    @Transactional
    protected ChatMessageDto persist(com.krickbuzz.live.entity.User user, com.krickbuzz.live.entity.Match match, String text) {
        var message = new ChatMessage();
        message.setUser(user); message.setMatch(match); message.setContent(text); message.setMessageType(MessageType.TEXT);
        return ChatMessageDto.from(messages.saveAndFlush(message));
    }
}
