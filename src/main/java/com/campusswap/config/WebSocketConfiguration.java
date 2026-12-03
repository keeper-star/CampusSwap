package com.campusswap.config;

import com.campusswap.websocket.ChatSocketHandler;
import org.springframework.beans.factory.annotation.Value;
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
     * 允许的来源白名单（逗号分隔），由配置注入，避免任意站点都能建立连接
     */
    @Value("${campusswap.websocket.allowed-origins:http://localhost:*,http://127.0.0.1:*}")
    private String allowedOrigins;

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
        String[] origins = allowedOrigins.split(",");
        for (int i = 0; i < origins.length; i++) {
            origins[i] = origins[i].trim();
        }
        registry.addHandler(chatSocketHandler, "/ws").setAllowedOriginPatterns(origins);
    }
}