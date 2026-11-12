package com.campusswap.Utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

/**
 * JWT 签发与解析（HS256），有效期取 campusswap.jwt.expire-days。
 */
@Component
public class JwtUtils {

    @Value("${campusswap.jwt.secret:REPLACE_WITH_AT_LEAST_32_BYTES_RANDOM_SECRET}")
    private String secret;

    @Value("${campusswap.jwt.expire-days:7}")
    private long expireDays;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public long expireSeconds() {
        return Duration.ofDays(expireDays).getSeconds();
    }

    public String createToken(Long userId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireSeconds() * 1000))
                .signWith(key())
                .compact();
    }

    /** 解析失败（过期/伪造/格式错误）统一返回 null。 */
    public Long parseUserId(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key()).build()
                    .parseSignedClaims(token).getPayload();
            return Long.valueOf(claims.getSubject());
        } catch (Exception e) {
            return null;
        }
    }
}
