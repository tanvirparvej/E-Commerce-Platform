package com.ecommerce.cart.infrastructure.cache;

import com.ecommerce.cart.domain.model.Cart;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.cart.domain.model.CartOwnerType;
import com.ecommerce.cart.domain.repository.CartRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Optional;

/**
 * Redis-backed implementation of {@link CartRepository} using Jackson JSON serialization.
 */
@Repository
public class RedisCartRepository implements CartRepository {

    private final RedisTemplate<String, Cart> cartRedisTemplate;
    private final Duration userTtl;
    private final Duration guestTtl;

    public RedisCartRepository(
            RedisTemplate<String, Cart> cartRedisTemplate,
            @Value("${app.cart.user-ttl-days:30}") long userTtlDays,
            @Value("${app.cart.guest-ttl-days:7}") long guestTtlDays
    ) {
        this.cartRedisTemplate = cartRedisTemplate;
        this.userTtl = Duration.ofDays(userTtlDays);
        this.guestTtl = Duration.ofDays(guestTtlDays);
    }

    @Override
    public Optional<Cart> findByOwner(CartOwner owner) {
        Cart cart = cartRedisTemplate.opsForValue().get(owner.redisKey());
        return Optional.ofNullable(cart);
    }

    @Override
    public void save(CartOwner owner, Cart cart) {
        Duration ttl = owner.type() == CartOwnerType.USER ? userTtl : guestTtl;
        cartRedisTemplate.opsForValue().set(owner.redisKey(), cart, ttl);
    }

    @Override
    public void deleteByOwner(CartOwner owner) {
        cartRedisTemplate.delete(owner.redisKey());
    }
}
