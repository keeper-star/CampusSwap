package com.campusswap.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.campusswap.utils.RedisConstants.JWT_KEY;
import static com.campusswap.utils.RedisConstants.TOKEN_TIME;

/**
 * 登录令牌管理：JWT 签名 + Redis 白名单。
 * JWT 自身携带 userId 与 jti，用 JWT_SECRET 做 HMAC 签名，服务端验签即可确认身份；
 * Redis 白名单 login:jwt:&lt;jti&gt; 用于保留「登出即时失效 / 封禁踢下线 / 滑动续期」能力。
 * 实际有效期由 TOKEN_TIME 控制，JWT 的 expire-days 只是硬上限。
 */
@Component
public class JwtUtil {

    @Value("${campusswap.jwt.secret}")
    private String secret;

    @Value("${campusswap.jwt.expire-days:7}")
    private long expireDays;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private SecretKey key;

    @PostConstruct
    public void init() {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET 必须至少 32 字节，请通过环境变量注入强随机值");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    /** 签发令牌并写入 Redis 白名单 */
    public String issue(Long userId) {
        String jti = UUID.randomUUID().toString().replace("-", "");
        long now = System.currentTimeMillis();
        String token = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("jti", jti)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireDays * 24L * 60 * 60 * 1000))
                .signWith(key)
                .compact();
        stringRedisTemplate.opsForValue().set(
                JWT_KEY + jti, String.valueOf(userId), TOKEN_TIME, TimeUnit.MINUTES);
        return token;
    }

    /** 验签 + 白名单校验；通过则续期并返回 userId，否则返回 null */
    public Long verify(String token) {
        TokenInfo info = parse(token);
        if (info == null) {
            return null;
        }
        String whitelisted = stringRedisTemplate.opsForValue().get(JWT_KEY + info.jti);
        if (whitelisted == null || !whitelisted.equals(String.valueOf(info.userId))) {
            return null;
        }
        stringRedisTemplate.expire(JWT_KEY + info.jti, TOKEN_TIME, TimeUnit.MINUTES);
        return info.userId;
    }

    /** 登出 / 封禁：撤销白名单，令牌立即失效 */
    public void revoke(String token) {
        TokenInfo info = parse(token);
        if (info != null) {
            stringRedisTemplate.delete(JWT_KEY + info.jti);
        }
    }

    /**
     * 撤销指定用户名下的全部 JWT 白名单，用于封禁后的即时踢下线。
     * 白名单 key 以 jti 命名、value 存 userId，因此需按 value 反查；
     * 用 SCAN 而非 KEYS，避免阻塞 Redis。封禁是低频操作，逐条 GET 可接受。
     */
    public void revokeUser(Long userId) {
        if (userId == null) {
            return;
        }
        String uid = String.valueOf(userId);
        Set<String> expiredKeys = new HashSet<>();
        try (Cursor<String> cursor = stringRedisTemplate.scan(
                ScanOptions.scanOptions().match(JWT_KEY + "*").count(500).build())) {
            cursor.forEachRemaining(key -> {
                if (uid.equals(stringRedisTemplate.opsForValue().get(key))) {
                    expiredKeys.add(key);
                }
            });
        }
        if (!expiredKeys.isEmpty()) {
            stringRedisTemplate.delete(expiredKeys);
        }
    }

    /** 只做验签与解析，不访问 Redis */
    private TokenInfo parse(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Object jtiObj = claims.get("jti");
            if (jtiObj == null || claims.getSubject() == null) {
                return null;
            }
            return new TokenInfo(Long.valueOf(claims.getSubject()), jtiObj.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private static class TokenInfo {
        final Long userId;
        final String jti;

        TokenInfo(Long userId, String jti) {
            this.userId = userId;
            this.jti = jti;
        }
    }
}
