package com.ecommerce.order.infrastructure.cache;

import com.ecommerce.order.api.dto.OrderResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed 24h idempotency cache keyed by {@code order:idempotency:{userId}:{key}}.
 */
@Component
public class OrderIdempotencyCache {

    private static final Logger log = LoggerFactory.getLogger(OrderIdempotencyCache.class);
    private static final String KEY_PREFIX = "order:idempotency:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public OrderIdempotencyCache(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${order.idempotency.ttl-hours:24}") long ttlHours
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = Duration.ofHours(ttlHours);
    }

    public Optional<OrderResponse> get(UUID userId, String idempotencyKey) {
        String redisKey = buildKey(userId, idempotencyKey);
        try {
            String raw = redisTemplate.opsForValue().get(redisKey);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(raw, OrderResponse.class));
        } catch (Exception ex) {
            log.warn("Failed reading idempotency cache for key={}: {}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }

    public void put(UUID userId, String idempotencyKey, OrderResponse response) {
        String redisKey = buildKey(userId, idempotencyKey);
        try {
            String json = objectMapper.writeValueAsString(response);
            redisTemplate.opsForValue().set(redisKey, json, ttl);
        } catch (JsonProcessingException ex) {
            log.warn("Failed serializing OrderResponse for idempotency cache key={}: {}", redisKey, ex.getMessage());
        } catch (Exception ex) {
            log.warn("Failed writing idempotency cache for key={}: {}", redisKey, ex.getMessage());
        }
    }

    public static String buildKey(UUID userId, String idempotencyKey) {
        return KEY_PREFIX + userId + ":" + idempotencyKey;
    }
}
