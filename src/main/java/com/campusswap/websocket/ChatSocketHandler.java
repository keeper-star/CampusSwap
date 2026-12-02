package com.campusswap.websocket;

import com.campusswap.utils.JwtUtil;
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

/**
 * 聊天 WebSocket 处理器（Spring 原生 WebSocketHandler，不依赖 JSR-356 的 @ServerEndpoint）
 * 连接地址：/api/v1/ws?token=xxx
 */
@Component
public class ChatSocketHandler extends TextWebSocketHandler {

    private static final String USER_ID_ATTR = "userId";

    /** userId -> session */
    private static final Map<Long, WebSocketSession> SESSIONS = new ConcurrentHashMap<>();

    private final JwtUtil jwtUtil;

    public ChatSocketHandler(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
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

    /** 强制断开指定用户的连接（封禁 / 踢下线），防止已撤销的 token 继续接收推送 */
    public void closeForUser(Long userId) {
        if (userId == null) {
            return;
        }
        WebSocketSession session = SESSIONS.remove(userId);
        if (session != null && session.isOpen()) {
            try {
                session.close(new CloseStatus(1008, "account banned"));
            } catch (IOException ignored) {
                // 连接可能已被客户端断开，忽略
            }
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