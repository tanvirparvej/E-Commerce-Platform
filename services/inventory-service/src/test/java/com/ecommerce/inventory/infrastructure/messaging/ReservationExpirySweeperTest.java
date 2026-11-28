package com.ecommerce.inventory.infrastructure.messaging;

import com.ecommerce.inventory.application.command.InventoryOutboxSupport;
import com.ecommerce.inventory.application.command.InventoryTransactionRunner;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import com.ecommerce.inventory.domain.model.ReservationStatus;
import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import com.ecommerce.inventory.domain.model.StockReservation;
import com.ecommerce.inventory.domain.repository.InventoryOutboxRepository;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.StockLedgerRepository;
import com.ecommerce.inventory.domain.repository.StockReservationRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationExpirySweeperTest {

    @Mock
    private StockReservationRepository stockReservationRepository;
    @Mock
    private InventoryWriteRepository inventoryWriteRepository;
    @Mock
    private StockLedgerRepository stockLedgerRepository;
    @Mock
    private InventoryOutboxRepository outboxRepository;
    @Mock
    private RedissonLockService lockService;

    private ReservationExpirySweeper sweeper;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        InventoryOutboxSupport outboxSupport = new InventoryOutboxSupport(outboxRepository, objectMapper);
        sweeper = new ReservationExpirySweeper(
                stockReservationRepository,
                inventoryWriteRepository,
                stockLedgerRepository,
                outboxSupport,
                lockService,
                new InventoryTransactionRunner()
        );
    }

    @Test
    void expiresStaleReservationReleasesStockAndEmitsStockChanged() {
        UUID reservationId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        StockReservation expired = new StockReservation(
                reservationId, orderId, "SKU-EXP", 2, Instant.now().minusSeconds(60)
        );
        InventoryItem item = new InventoryItem(UUID.randomUUID(), "SKU-EXP", "WH-1", 0, 2);

        when(stockReservationRepository.findByStatusAndExpiresAtBefore(eq(ReservationStatus.RESERVED), any(Instant.class)))
                .thenReturn(List.of(expired));
        doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(1);
            runnable.run();
            return null;
        }).when(lockService).executeWithLock(eq("SKU-EXP"), any(Runnable.class));
        when(stockReservationRepository.findById(reservationId)).thenReturn(Optional.of(expired));
        when(inventoryWriteRepository.findBySku("SKU-EXP")).thenReturn(Optional.of(item));

        sweeper.releaseExpiredReservations();

        assertThat(item.getAvailableQty()).isEqualTo(2);
        assertThat(item.getReservedQty()).isZero();
        assertThat(expired.getStatus()).isEqualTo(ReservationStatus.EXPIRED);

        ArgumentCaptor<StockLedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(StockLedgerEntry.class);
        verify(stockLedgerRepository).save(ledgerCaptor.capture());
        assertThat(ledgerCaptor.getValue().getDelta()).isEqualTo(2);
        assertThat(ledgerCaptor.getValue().getReason()).isEqualTo("RESERVATION_EXPIRED");

        ArgumentCaptor<InventoryOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(InventoryOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(InventoryTopicConstants.INVENTORY_STOCK_CHANGED);
    }

    @Test
    void skipsReservationIfAlreadyCommittedBeforeLockAcquired() {
        UUID reservationId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        StockReservation candidate = new StockReservation(
                reservationId, orderId, "SKU-RACE", 2, Instant.now().minusSeconds(60)
        );
        StockReservation alreadyCommitted = new StockReservation(
                reservationId, orderId, "SKU-RACE", 2, Instant.now().minusSeconds(60)
        );
        alreadyCommitted.markCommitted();

        when(stockReservationRepository.findByStatusAndExpiresAtBefore(eq(ReservationStatus.RESERVED), any(Instant.class)))
                .thenReturn(List.of(candidate));
        doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(1);
            runnable.run();
            return null;
        }).when(lockService).executeWithLock(eq("SKU-RACE"), any(Runnable.class));
        when(stockReservationRepository.findById(reservationId)).thenReturn(Optional.of(alreadyCommitted));

        sweeper.releaseExpiredReservations();

        verify(inventoryWriteRepository, never()).save(any());
        verify(stockLedgerRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }
}
