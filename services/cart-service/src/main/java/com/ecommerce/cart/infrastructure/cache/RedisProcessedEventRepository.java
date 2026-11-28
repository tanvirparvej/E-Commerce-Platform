package com.ecommerce.cart.infrastructure.cache;

import com.ecommerce.cart.domain.repository.ProcessedEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Stores processed Kafka event IDs in Redis under cart:processed:{eventId} with a 7-day TTL.
 */
@Repository
public class RedisProcessedEventRepository implements ProcessedEventRepository {

    private static final String KEY_PREFIX = "cart:processed:";

    private final StringRedisTemplate stringRedisTemplate;
    private final Duration processedEventTtl;

    public RedisProcessedEventRepository(
            StringRedisTemplate stringRedisTemplate,
            @Value("${app.cart.processed-event-ttl-days:7}") long processedEventTtlDays
    ) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.processedEventTtl = Duration.ofDays(processedEventTtlDays);
    }

    @Override
    public boolean claimEvent(UUID eventId) {
        Boolean claimed = stringRedisTemplate.opsForValue()
                .setIfAbsent(keyFor(eventId), Instant.now().toString(), processedEventTtl);
        return Boolean.TRUE.equals(claimed);
    }

    @Override
    public void releaseEvent(UUID eventId) {
        stringRedisTemplate.delete(keyFor(eventId));
    }

    public static String keyFor(UUID eventId) {
        return KEY_PREFIX + eventId;
    }
}
