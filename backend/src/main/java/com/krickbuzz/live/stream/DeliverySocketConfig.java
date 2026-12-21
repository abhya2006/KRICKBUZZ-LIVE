package com.krickbuzz.live.stream;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.beans.factory.annotation.Value;

@Configuration
@EnableWebSocket
public class DeliverySocketConfig implements WebSocketConfigurer {
    private final DeliverySocketHandler handler;
    private final ChatSocketHandler chat;
    private final String[] allowedOrigins;

    public DeliverySocketConfig(DeliverySocketHandler handler, ChatSocketHandler chat,
                                @Value("${app.cors.allowed-origins}") String allowedOrigins) {
        this.handler = handler; this.chat = chat; this.allowedOrigins = allowedOrigins.split("\\s*,\\s*");
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws").setAllowedOrigins(allowedOrigins);
        registry.addHandler(chat, "/ws/chat").setAllowedOrigins(allowedOrigins);
    }
}
