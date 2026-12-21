package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.ChatMessageDto;
import com.krickbuzz.live.service.ChatReadService;
import com.krickbuzz.live.service.ChatWriteService;
import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.auth.AuthPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ChatController {
    private final DeliveryService matches;
    private final ChatReadService chat;
    private final ChatWriteService writer;

    public ChatController(DeliveryService matches, ChatReadService chat, ChatWriteService writer) { this.matches = matches; this.chat = chat; this.writer = writer; }

    @GetMapping("/api/matches/{id}/chat")
    public List<ChatMessageDto> recent(@PathVariable String id) { return chat.recent(matches.resolve(id).id()); }

    @PostMapping("/api/matches/{id}/chat")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageDto post(@PathVariable String id, @AuthenticationPrincipal AuthPrincipal fan,
                               @Valid @RequestBody ChatRequest request) {
        var match = matches.resolve(id);
        return writer.post(match.id(), fan.id(), request.text());
    }

    public record ChatRequest(@NotBlank @Size(max = 300) String text) {}
}
