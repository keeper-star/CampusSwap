package com.campusswap.Utils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

import static com.campusswap.Utils.RedisConstants.TOKEN_KEY;
import static com.campusswap.Utils.RedisConstants.TOKEN_TIME;

@Component
public class UserTokenFlush implements HandlerInterceptor {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            String token = auth.substring(7);   // 去掉 "Bearer "，只取真正的 token
            String userId = stringRedisTemplate.opsForValue().get(TOKEN_KEY + token);
            if (userId != null) {
                // ③ 存 ThreadLocal（两个都存）
                BaseContext.saveUserId(Long.parseLong(userId));
                BaseContext.saveToken(token);

                // ④ 续期（key 方向正确了）
                stringRedisTemplate.expire(TOKEN_KEY + token, TOKEN_TIME, TimeUnit.MINUTES);
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        // ⑤ 移除 ThreadLocal
        BaseContext.close();
    }
}
