package com.campusswap.config;

import com.campusswap.WebSocket.ChatSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置：使用 Spring 原生 WebSocketHandler 的方式注册 /ws
 * 路径会带上 server.servlet.context-path，最终地址为 /api/v1/ws
 */
@Configuration
@EnableWebSocket
public class WebSocketConfiguration implements WebSocketConfigurer {

    /**
     * 聊天处理器
     */
    private final ChatSocketHandler chatSocketHandler;

    /**
     * 构造函数注入处理器
     * @param chatSocketHandler 聊天处理器
     */
    public WebSocketConfiguration(ChatSocketHandler chatSocketHandler) {
        this.chatSocketHandler = chatSocketHandler;
    }

    /**
     * 注册处理器
     * @param registry 注册器
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatSocketHandler, "/ws").setAllowedOriginPatterns("*");
    }
}
