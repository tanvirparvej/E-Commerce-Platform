package com.ecommerce.auth.infrastructure.cache;

import com.ecommerce.auth.domain.exception.AccountLockedException;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Tracks failed login attempts per email in Redis to mitigate brute-force attacks.
 */
@Service
public class LoginAttemptService {

    private static final String KEY_PREFIX = "auth:login_attempts:";

    private final StringRedisTemplate redisTemplate;
    private final AuthProperties authProperties;

    public LoginAttemptService(StringRedisTemplate redisTemplate, AuthProperties authProperties) {
        this.redisTemplate = redisTemplate;
        this.authProperties = authProperties;
    }

    public void assertNotLocked(String email) {
        String raw = redisTemplate.opsForValue().get(keyFor(email));
        if (raw == null) {
            return;
        }
        try {
            int attempts = Integer.parseInt(raw);
            if (attempts >= authProperties.getMaxLoginAttempts()) {
                throw new AccountLockedException();
            }
        } catch (NumberFormatException ignored) {
            redisTemplate.delete(keyFor(email));
        }
    }

    public void recordFailedAttempt(String email) {
        String key = keyFor(email);
        Long attempts = redisTemplate.opsForValue().increment(key);
        if (attempts != null && attempts == 1L) {
            redisTemplate.expire(key, authProperties.getLoginLockDuration());
        }
    }

    public void clearAttempts(String email) {
        redisTemplate.delete(keyFor(email));
    }

    static String keyFor(String email) {
        return KEY_PREFIX + email.trim().toLowerCase(Locale.ROOT);
    }
}
