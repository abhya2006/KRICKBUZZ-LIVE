package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.repository.ChatMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class ChatReadService {
    private final ChatMessageRepository messages;

    public ChatReadService(ChatMessageRepository messages) { this.messages = messages; }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> recent(UUID matchId) {
        var result = new ArrayList<>(messages.findTop50ByMatchIdOrderByCreatedAtDescIdDesc(matchId)
                .stream().map(ChatMessageDto::from).toList());
        Collections.reverse(result);
        return result;
    }
}
