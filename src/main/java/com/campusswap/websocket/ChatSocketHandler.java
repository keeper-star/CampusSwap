package com.campusswap.websocket;

import cn.hutool.json.JSONUtil;
import com.campusswap.config.WebSocketRedisConfig;
import com.campusswap.utils.JwtUtil;
import lombok.extern.slf4j.Slf4j;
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
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 聊天 WebSocket 处理器（Spring 原生 WebSocketHandler，不依赖 JSR-356 的 @ServerEndpoint）
 * 连接地址：/api/v1/ws?token=xxx（浏览器 WebSocket 无法自定义 Header，token 只能走 query）
 */
@Slf4j
@Component
public class ChatSocketHandler extends TextWebSocketHandler {

    private static final String USER_ID_ATTR = "userId";

    /** userId -> 该用户所有在线连接（同一账号可多标签页 / 多端同时在线） */
    private static final Map<Long, Set<WebSocketSession>> SESSIONS = new ConcurrentHashMap<>();

    private final JwtUtil jwtUtil;

    private final StringRedisTemplate stringRedisTemplate;

    public ChatSocketHandler(JwtUtil jwtUtil, StringRedisTemplate stringRedisTemplate) {
        this.jwtUtil = jwtUtil;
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
        // 存储 userId -> sessions 关系
        session.getAttributes().put(USER_ID_ATTR, userId);
        SESSIONS.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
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
        removeSession(session);
    }

    /**
     * 发生错误
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        removeSession(session);
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    /**
     * 向指定用户推送文本消息（通过 Redis Pub/Sub 广播，多实例部署时任意实例都能收到）
     * @param userId
     * @param text
     */
    public void sendToUser(Long userId, String text) {
        if (userId == null || text == null) {
            return;
        }
        publish(userId, "MESSAGE", text);
    }

    /** 强制断开指定用户的连接（封禁 / 踢下线），防止已撤销的 token 继续接收推送 */
    public void closeForUser(Long userId) {
        if (userId == null) {
            return;
        }
        publish(userId, "CLOSE", null);
    }

    /**
     * 仅向本实例持有该用户的连接推送（由 Redis 订阅者调用）
     */
    public void deliverToLocalUser(Long userId, String text) {
        if (userId == null || text == null) {
            return;
        }
        Set<WebSocketSession> sessions = SESSIONS.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession session : sessions) {
            if (session == null || !session.isOpen()) {
                removeSession(session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(new TextMessage(text));
                }
            } catch (IOException e) {
                removeSession(session);
            }
        }
    }

    /**
     * 仅关闭本实例持有该用户的连接（由 Redis 订阅者调用）
     */
    public void closeLocalUser(Long userId) {
        Set<WebSocketSession> sessions = SESSIONS.remove(userId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (WebSocketSession session : sessions) {
            if (session != null && session.isOpen()) {
                try {
                    session.close(new CloseStatus(1008, "account banned"));
                } catch (IOException ignored) {
                    // 连接可能已被客户端断开，忽略
                }
            }
        }
    }

    /**
     * 把推送/关闭事件发到 Redis 频道，由各实例的订阅者投递给本地连接
     */
    private void publish(Long userId, String action, String text) {
        Map<String, Object> event = new HashMap<>();
        event.put("action", action);
        event.put("userId", userId);
        if (text != null) {
            event.put("text", text);
        }
        try {
            stringRedisTemplate.convertAndSend(WebSocketRedisConfig.WS_BROADCAST_CHANNEL, JSONUtil.toJsonStr(event));
        } catch (Exception e) {
            // Redis 不可用时降级为单实例投递，避免消息完全丢失
            log.warn("WebSocket 广播失败，降级为本地投递: userId={}, action={}", userId, action, e);
            if ("CLOSE".equals(action)) {
                closeLocalUser(userId);
            } else {
                deliverToLocalUser(userId, text);
            }
        }
    }

    /**
     * 从本地会话表中移除连接，用户没有连接时一并清理
     */
    private void removeSession(WebSocketSession session) {
        if (session == null) {
            return;
        }
        Object userId = session.getAttributes().get(USER_ID_ATTR);
        if (!(userId instanceof Long)) {
            return;
        }
        Long uid = (Long) userId;
        Set<WebSocketSession> sessions = SESSIONS.get(uid);
        if (sessions == null) {
            return;
        }
        sessions.remove(session);
        if (sessions.isEmpty()) {
            SESSIONS.remove(uid, sessions);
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
        // 验签 + 白名单校验，命中后由 JwtUtil 完成滑动续期
        return jwtUtil.verify(token);
    }
}
