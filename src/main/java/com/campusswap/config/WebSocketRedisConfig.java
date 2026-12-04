package com.campusswap.config;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.campusswap.websocket.ChatSocketHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * WebSocket 多实例广播：发送/关闭事件走 Redis 频道，各实例订阅后投递给本地连接
 */
@Slf4j
@Configuration
public class WebSocketRedisConfig {

    /** WebSocket 推送广播频道 */
    public static final String WS_BROADCAST_CHANNEL = "campusswap:ws:broadcast";

    @Bean
    public RedisMessageListenerContainer wsRedisListenerContainer(RedisConnectionFactory connectionFactory,
                                                                  ChatSocketHandler chatSocketHandler) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) -> {
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            JSONObject event;
            try {
                event = JSONUtil.parseObj(body);
            } catch (Exception e) {
                log.warn("忽略无法解析的 WebSocket 广播消息: {}", body, e);
                return;
            }
            Long userId = event.getLong("userId");
            if (userId == null) {
                return;
            }
            if ("CLOSE".equals(event.getStr("action"))) {
                chatSocketHandler.closeLocalUser(userId);
            } else {
                chatSocketHandler.deliverToLocalUser(userId, event.getStr("text"));
            }
        }, new ChannelTopic(WS_BROADCAST_CHANNEL));
        return container;
    }
}
