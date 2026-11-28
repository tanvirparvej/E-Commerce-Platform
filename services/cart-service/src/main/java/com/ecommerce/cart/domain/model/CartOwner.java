package com.ecommerce.cart.domain.model;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * Value object identifying the owner of a cart and its corresponding Redis key and TTL.
 */
public record CartOwner(
        CartOwnerType type,
        String id
) {
    private static final String USER_KEY_PREFIX = "cart:user:";
    private static final String GUEST_KEY_PREFIX = "cart:guest:";
    private static final Duration USER_TTL = Duration.ofDays(30);
    private static final Duration GUEST_TTL = Duration.ofDays(7);

    public CartOwner {
        Objects.requireNonNull(type, "Cart owner type is required");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Cart owner id must not be blank");
        }
        id = id.trim();
    }

    public static CartOwner user(UUID userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        return new CartOwner(CartOwnerType.USER, userId.toString());
    }

    public static CartOwner guest(String guestToken) {
        return new CartOwner(CartOwnerType.GUEST, guestToken);
    }

    public String redisKey() {
        return type == CartOwnerType.USER
                ? USER_KEY_PREFIX + id
                : GUEST_KEY_PREFIX + id;
    }

    public Duration ttl() {
        return type == CartOwnerType.USER ? USER_TTL : GUEST_TTL;
    }
}
