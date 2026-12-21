package com.krickbuzz.live.stream;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class DeliverySocketConfig implements WebSocketConfigurer {
    private final DeliverySocketHandler handler;
    private final ChatSocketHandler chat;

    public DeliverySocketConfig(DeliverySocketHandler handler, ChatSocketHandler chat) { this.handler = handler; this.chat = chat; }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws");
        registry.addHandler(chat, "/ws/chat");
    }
}
