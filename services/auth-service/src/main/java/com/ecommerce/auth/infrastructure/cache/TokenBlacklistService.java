package com.ecommerce.auth.infrastructure.cache;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Stores revoked JWT jti identifiers in Redis until the access token naturally expires.
 */
@Service
public class TokenBlacklistService {

    private static final String KEY_PREFIX = "auth:blacklist:";

    private final StringRedisTemplate redisTemplate;

    public TokenBlacklistService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void blacklist(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        Duration remaining = Duration.between(Instant.now(), expiresAt);
        if (remaining.isPositive()) {
            redisTemplate.opsForValue().set(keyFor(jti), "revoked", remaining);
        }
    }

    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        return Boolean.TRUE.equals(redisTemplate.hasKey(keyFor(jti)));
    }

    static String keyFor(String jti) {
        return KEY_PREFIX + jti;
    }
}
