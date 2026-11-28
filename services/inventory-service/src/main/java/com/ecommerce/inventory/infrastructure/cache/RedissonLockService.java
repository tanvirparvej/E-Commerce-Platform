package com.ecommerce.inventory.infrastructure.cache;

import com.ecommerce.inventory.domain.exception.InventoryLockException;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Acquires deadlock-free distributed Redisson locks keyed by {@code lock:inventory:sku:{sku}}.
 */
@Service
public class RedissonLockService {

    private static final String LOCK_KEY_PREFIX = "lock:inventory:sku:";

    private final RedissonClient redissonClient;
    private final long waitTimeMs;
    private final long leaseTimeMs;

    public RedissonLockService(
            RedissonClient redissonClient,
            @Value("${inventory.lock.wait-time-ms:3000}") long waitTimeMs,
            @Value("${inventory.lock.lease-time-ms:10000}") long leaseTimeMs
    ) {
        this.redissonClient = redissonClient;
        this.waitTimeMs = waitTimeMs;
        this.leaseTimeMs = leaseTimeMs;
    }

    public <T> T executeWithLock(String sku, Supplier<T> action) {
        return executeWithLocks(List.of(sku), action);
    }

    public void executeWithLock(String sku, Runnable action) {
        executeWithLocks(List.of(sku), () -> {
            action.run();
            return null;
        });
    }

    public <T> T executeWithLocks(Collection<String> skus, Supplier<T> action) {
        if (skus == null || skus.isEmpty()) {
            return action.get();
        }
        // Sort distinct SKUs deterministically to prevent multi-SKU distributed lock deadlocks.
        List<String> orderedSkus = skus.stream()
                .filter(sku -> sku != null && !sku.isBlank())
                .map(String::trim)
                .distinct()
                .sorted()
                .toList();

        List<RLock> acquiredLocks = new ArrayList<>(orderedSkus.size());
        try {
            for (String sku : orderedSkus) {
                RLock lock = redissonClient.getLock(LOCK_KEY_PREFIX + sku);
                boolean acquired = lock.tryLock(waitTimeMs, leaseTimeMs, TimeUnit.MILLISECONDS);
                if (!acquired) {
                    throw new InventoryLockException("Could not acquire inventory lock for SKU: " + sku);
                }
                acquiredLocks.add(lock);
            }
            return action.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new InventoryLockException("Interrupted while waiting for inventory lock");
        } finally {
            for (int i = acquiredLocks.size() - 1; i >= 0; i--) {
                RLock lock = acquiredLocks.get(i);
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        }
    }

    public void executeWithLocks(Collection<String> skus, Runnable action) {
        executeWithLocks(skus, () -> {
            action.run();
            return null;
        });
    }
}
