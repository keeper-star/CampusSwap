package com.campusswap.WebSocket;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static com.campusswap.Utils.RedisConstants.TOKEN_KEY;
import static com.campusswap.Utils.RedisConstants.TOKEN_TIME;

/**
 * 聊天 WebSocket 处理器（Spring 原生 WebSocketHandler，不依赖 JSR-356 的 @ServerEndpoint）
 * 连接地址：/api/v1/ws?token=xxx
 */
@Component
public class ChatSocketHandler extends TextWebSocketHandler {

    private static final String USER_ID_ATTR = "userId";

    /** userId -> session */
    private static final Map<Long, WebSocketSession> SESSIONS = new ConcurrentHashMap<>();

    private final StringRedisTemplate stringRedisTemplate;

    public ChatSocketHandler(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 连接成功
     * @param session
     * @throws Exception
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = resolveUserId(session);
        if (userId == null) {
            session.close(new CloseStatus(1008, "invalid token"));
            return;
        }
        // 存储 userId -> session 关系
        session.getAttributes().put(USER_ID_ATTR, userId);
        SESSIONS.put(userId, session);
    }

    /**
     * 收到消息
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();
        if (payload != null && payload.contains("PING")) {
            return;
        }
        // 发送消息统一走 REST 接口，这里无需处理
    }

    /**
     * 连接关闭
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object userId = session.getAttributes().get(USER_ID_ATTR);
        if (userId instanceof Long ) {
            SESSIONS.remove((Long) userId, session);
        }
    }

    /**
     * 发生错误
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        Object userId = session.getAttributes().get(USER_ID_ATTR);
        if (userId instanceof Long) {
            SESSIONS.remove((Long) userId, session);
        }
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    /**
     * 向指定用户推送文本消息
     * @param userId
     * @param text
     */
    public void sendToUser(Long userId, String text) {
        if (userId == null || text == null) {
            return;
        }
        WebSocketSession session = SESSIONS.get(userId);
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(text));
            }
        } catch (IOException e) {
            SESSIONS.remove(userId, session);
        }
    }

    /**
     * 从 WebSocketSession 中解析 userId
     * @param session
     * @return
     */
    private Long resolveUserId(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null || uri.getRawQuery() == null) {
            return null;
        }
        String token = null;
        for (String pair : uri.getRawQuery().split("&")) {
            if (pair.startsWith("token=")) {
                token = pair.substring("token=".length());
                break;
            }
        }
        if (token == null || token.isEmpty()) {
            return null;
        }
        token = URLDecoder.decode(token, StandardCharsets.UTF_8);
        String userId = stringRedisTemplate.opsForValue().get(TOKEN_KEY + token);
        stringRedisTemplate.expire(TOKEN_KEY + token, TOKEN_TIME, TimeUnit.MINUTES);
        if (userId == null) {
            return null;
        }
        try {
            return Long.valueOf(userId);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
