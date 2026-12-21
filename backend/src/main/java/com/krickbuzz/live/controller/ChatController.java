package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.service.ChatReadService;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ChatController {
    private final DeliveryService matches;
    private final ChatReadService chat;

    public ChatController(DeliveryService matches, ChatReadService chat) { this.matches = matches; this.chat = chat; }

    @GetMapping("/api/matches/{id}/chat")
    public List<ChatMessageDto> recent(@PathVariable String id) { return chat.recent(matches.resolve(id).id()); }
}
