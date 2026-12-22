package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.entity.ChatMessage;
import com.krickbuzz.live.entity.Match;
import com.krickbuzz.live.entity.MessageType;
import com.krickbuzz.live.entity.User;
import com.krickbuzz.live.repository.ChatMessageRepository;
import com.krickbuzz.live.stream.ChatMessageSignal;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatPersistenceService {
    private final ChatMessageRepository messages;
    private final ApplicationEventPublisher events;

    public ChatPersistenceService(ChatMessageRepository messages, ApplicationEventPublisher events) {
        this.messages = messages;
        this.events = events;
    }

    @Transactional
    public ChatMessageDto persist(User user, Match match, String text) {
        var message = new ChatMessage();
        message.setUser(user);
        message.setMatch(match);
        message.setContent(text);
        message.setMessageType(MessageType.TEXT);
        ChatMessageDto saved = ChatMessageDto.from(messages.saveAndFlush(message));
        events.publishEvent(new ChatMessageSignal(match.getId()));
        return saved;
    }
}
