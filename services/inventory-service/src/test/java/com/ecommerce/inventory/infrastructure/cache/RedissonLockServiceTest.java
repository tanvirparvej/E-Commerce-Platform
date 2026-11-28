package com.ecommerce.inventory.infrastructure.cache;

import com.ecommerce.inventory.domain.exception.InventoryLockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedissonLockServiceTest {

    @Mock
    private RedissonClient redissonClient;
    @Mock
    private RLock lockA;
    @Mock
    private RLock lockB;

    private RedissonLockService lockService;

    @BeforeEach
    void setUp() {
        lockService = new RedissonLockService(redissonClient, 500L, 2000L);
    }

    @Test
    void acquiresLocksInSortedOrderAndUnlocksInReverseOrder() throws InterruptedException {
        when(redissonClient.getLock("lock:inventory:sku:SKU-A")).thenReturn(lockA);
        when(redissonClient.getLock("lock:inventory:sku:SKU-B")).thenReturn(lockB);
        when(lockA.tryLock(500L, 2000L, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(lockB.tryLock(500L, 2000L, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(lockA.isHeldByCurrentThread()).thenReturn(true);
        when(lockB.isHeldByCurrentThread()).thenReturn(true);

        String result = lockService.executeWithLocks(List.of("SKU-B", "SKU-A", "SKU-B"), () -> "ok");

        assertThat(result).isEqualTo("ok");
        InOrder order = inOrder(lockA, lockB);
        order.verify(lockA).tryLock(500L, 2000L, TimeUnit.MILLISECONDS);
        order.verify(lockB).tryLock(500L, 2000L, TimeUnit.MILLISECONDS);
        order.verify(lockB).unlock();
        order.verify(lockA).unlock();
    }

    @Test
    void releasesAcquiredLocksWhenSubsequentLockFails() throws InterruptedException {
        when(redissonClient.getLock("lock:inventory:sku:SKU-A")).thenReturn(lockA);
        when(redissonClient.getLock("lock:inventory:sku:SKU-B")).thenReturn(lockB);
        when(lockA.tryLock(500L, 2000L, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(lockB.tryLock(500L, 2000L, TimeUnit.MILLISECONDS)).thenReturn(false);
        when(lockA.isHeldByCurrentThread()).thenReturn(true);

        assertThatThrownBy(() -> lockService.executeWithLocks(List.of("SKU-B", "SKU-A"), () -> "nope"))
                .isInstanceOf(InventoryLockException.class);

        verify(lockA).unlock();
        verify(lockB, never()).unlock();
    }
}
