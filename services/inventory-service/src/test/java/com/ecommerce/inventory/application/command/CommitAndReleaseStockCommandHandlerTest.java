package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import com.ecommerce.inventory.domain.model.ProcessedEvent;
import com.ecommerce.inventory.domain.model.ReservationStatus;
import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import com.ecommerce.inventory.domain.model.StockReservation;
import com.ecommerce.inventory.domain.repository.InventoryOutboxRepository;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.ProcessedEventRepository;
import com.ecommerce.inventory.domain.repository.StockLedgerRepository;
import com.ecommerce.inventory.domain.repository.StockReservationRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;
import com.ecommerce.inventory.infrastructure.messaging.InventoryTopicConstants;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommitAndReleaseStockCommandHandlerTest {

    @Mock
    private InventoryWriteRepository inventoryWriteRepository;
    @Mock
    private StockReservationRepository stockReservationRepository;
    @Mock
    private StockLedgerRepository stockLedgerRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private InventoryOutboxRepository outboxRepository;
    @Mock
    private RedissonLockService lockService;

    private CommitStockCommandHandler commitHandler;
    private ReleaseStockCommandHandler releaseHandler;

    @BeforeEach
    void setUp() {
        InventoryTransactionRunner txRunner = new InventoryTransactionRunner();
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        InventoryOutboxSupport outboxSupport = new InventoryOutboxSupport(outboxRepository, objectMapper);

        commitHandler = new CommitStockCommandHandler(
                inventoryWriteRepository,
                stockReservationRepository,
                stockLedgerRepository,
                processedEventRepository,
                lockService,
                txRunner
        );
        releaseHandler = new ReleaseStockCommandHandler(
                inventoryWriteRepository,
                stockReservationRepository,
                stockLedgerRepository,
                processedEventRepository,
                outboxSupport,
                lockService,
                txRunner
        );
    }

    @Test
    void commitDeductsReservedQtyAndMarksReservationCommitted() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        InventoryItem item = new InventoryItem(UUID.randomUUID(), "SKU-1", "WH-1", 5, 3);
        StockReservation reservation = new StockReservation(
                UUID.randomUUID(), orderId, "SKU-1", 3, Instant.now().plusSeconds(600)
        );

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        stubLockService();
        when(stockReservationRepository.findByOrderId(orderId)).thenReturn(List.of(reservation));
        when(inventoryWriteRepository.findBySkuIn(List.of("SKU-1"))).thenReturn(List.of(item));

        commitHandler.handle(new CommitStockCommand(eventId, orderId, List.of(new InventoryItemQuantity("SKU-1", 3)), "corr-1"));

        assertThat(item.getAvailableQty()).isEqualTo(5);
        assertThat(item.getReservedQty()).isZero();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.COMMITTED);

        verify(inventoryWriteRepository).save(item);
        verify(stockReservationRepository).save(reservation);
        verify(outboxRepository, never()).save(any());

        ArgumentCaptor<StockLedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(StockLedgerEntry.class);
        verify(stockLedgerRepository).save(ledgerCaptor.capture());
        assertThat(ledgerCaptor.getValue().getDelta()).isZero();
        assertThat(ledgerCaptor.getValue().getReason()).isEqualTo("COMMIT");
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void releaseReturnsReservedQtyToAvailableAndEmitsStockChanged() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        InventoryItem item = new InventoryItem(UUID.randomUUID(), "SKU-1", "WH-1", 0, 4);
        StockReservation reservation = new StockReservation(
                UUID.randomUUID(), orderId, "SKU-1", 4, Instant.now().plusSeconds(600)
        );

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        stubLockService();
        when(stockReservationRepository.findByOrderId(orderId)).thenReturn(List.of(reservation));
        when(inventoryWriteRepository.findBySkuIn(List.of("SKU-1"))).thenReturn(List.of(item));

        releaseHandler.handle(new ReleaseStockCommand(
                eventId,
                orderId,
                "PAYMENT_FAILED",
                List.of(new InventoryItemQuantity("SKU-1", 4)),
                "corr-2"
        ));

        assertThat(item.getAvailableQty()).isEqualTo(4);
        assertThat(item.getReservedQty()).isZero();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.RELEASED);

        ArgumentCaptor<StockLedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(StockLedgerEntry.class);
        verify(stockLedgerRepository).save(ledgerCaptor.capture());
        assertThat(ledgerCaptor.getValue().getDelta()).isEqualTo(4);
        assertThat(ledgerCaptor.getValue().getReason()).isEqualTo("RELEASE:PAYMENT_FAILED");

        ArgumentCaptor<InventoryOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(InventoryOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(InventoryTopicConstants.INVENTORY_STOCK_CHANGED);
        assertThat(outboxCaptor.getValue().getPayload()).contains("\"inStock\":true");

        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    private void stubLockService() {
        doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(1);
            runnable.run();
            return null;
        }).when(lockService).executeWithLocks(anyCollection(), any(Runnable.class));
    }
}
