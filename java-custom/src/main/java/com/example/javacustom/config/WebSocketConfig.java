package com.example.javacustom.config;

import com.example.javacustom.websocket.MessageWebSocketHandler;
import com.example.javacustom.websocket.WebSocketAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置：注册消息推送端点 {@code /ws/messages}，握手时走 JWT 鉴权拦截器。
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final MessageWebSocketHandler messageWebSocketHandler;

    private final WebSocketAuthInterceptor webSocketAuthInterceptor;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(messageWebSocketHandler, "/ws/messages")
                .addInterceptors(webSocketAuthInterceptor)
                // 原生 App 无 Origin；H5 调试 / 部署跨域时允许任意来源（鉴权仍依赖 token）
                .setAllowedOriginPatterns("*");
    }
}
