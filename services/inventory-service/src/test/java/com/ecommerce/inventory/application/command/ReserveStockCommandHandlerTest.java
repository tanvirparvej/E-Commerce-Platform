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
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReserveStockCommandHandlerTest {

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

    private ReserveStockCommandHandler handler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        InventoryOutboxSupport outboxSupport = new InventoryOutboxSupport(outboxRepository, objectMapper);
        handler = new ReserveStockCommandHandler(
                inventoryWriteRepository,
                stockReservationRepository,
                stockLedgerRepository,
                processedEventRepository,
                outboxSupport,
                lockService,
                new InventoryTransactionRunner(),
                15L
        );
    }

    @Test
    void reservesMultipleSkusAtomicallyAndEmitsOutboxEvents() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        InventoryItem itemA = new InventoryItem(UUID.randomUUID(), "SKU-A", "WH-1", 10, 0);
        InventoryItem itemB = new InventoryItem(UUID.randomUUID(), "SKU-B", "WH-1", 2, 1);

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        stubLockService();
        when(stockReservationRepository.findByOrderId(orderId)).thenReturn(List.of());
        when(inventoryWriteRepository.findBySkuIn(anyCollection())).thenReturn(List.of(itemA, itemB));

        boolean reserved = handler.handle(new ReserveStockCommand(
                eventId,
                orderId,
                List.of(new InventoryItemQuantity("SKU-A", 3), new InventoryItemQuantity("SKU-B", 2)),
                "corr-123"
        ));

        assertThat(reserved).isTrue();
        assertThat(itemA.getAvailableQty()).isEqualTo(7);
        assertThat(itemA.getReservedQty()).isEqualTo(3);
        assertThat(itemB.getAvailableQty()).isZero();
        assertThat(itemB.getReservedQty()).isEqualTo(3);

        ArgumentCaptor<StockReservation> resCaptor = ArgumentCaptor.forClass(StockReservation.class);
        verify(stockReservationRepository, times(2)).save(resCaptor.capture());
        assertThat(resCaptor.getAllValues())
                .allSatisfy(r -> {
                    assertThat(r.getOrderId()).isEqualTo(orderId);
                    assertThat(r.getStatus()).isEqualTo(ReservationStatus.RESERVED);
                    assertThat(r.getExpiresAt()).isAfter(Instant.now().plusSeconds(600));
                });

        ArgumentCaptor<StockLedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(StockLedgerEntry.class);
        verify(stockLedgerRepository, times(2)).save(ledgerCaptor.capture());
        assertThat(ledgerCaptor.getAllValues())
                .extracting(StockLedgerEntry::getDelta)
                .containsExactlyInAnyOrder(-3, -2);

        ArgumentCaptor<InventoryOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(InventoryOutboxEvent.class);
        verify(outboxRepository, times(3)).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getAllValues())
                .extracting(InventoryOutboxEvent::getEventType)
                .containsExactlyInAnyOrder(
                        InventoryTopicConstants.INVENTORY_STOCK_CHANGED,
                        InventoryTopicConstants.INVENTORY_STOCK_CHANGED,
                        InventoryTopicConstants.INVENTORY_RESERVED
                );

        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void failsAtomicallyWhenOneSkuLacksStockWithoutModifyingAnySku() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        InventoryItem itemA = new InventoryItem(UUID.randomUUID(), "SKU-A", "WH-1", 10, 0);
        InventoryItem itemB = new InventoryItem(UUID.randomUUID(), "SKU-B", "WH-1", 1, 0);

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        stubLockService();
        when(stockReservationRepository.findByOrderId(orderId)).thenReturn(List.of());
        when(inventoryWriteRepository.findBySkuIn(anyCollection())).thenReturn(List.of(itemA, itemB));

        boolean reserved = handler.handle(new ReserveStockCommand(
                eventId,
                orderId,
                List.of(new InventoryItemQuantity("SKU-A", 4), new InventoryItemQuantity("SKU-B", 2)),
                "corr-456"
        ));

        assertThat(reserved).isFalse();
        assertThat(itemA.getAvailableQty()).isEqualTo(10);
        assertThat(itemA.getReservedQty()).isZero();
        assertThat(itemB.getAvailableQty()).isEqualTo(1);
        assertThat(itemB.getReservedQty()).isZero();

        verify(inventoryWriteRepository, never()).save(any());
        verify(stockReservationRepository, never()).save(any());
        verify(stockLedgerRepository, never()).save(any());

        ArgumentCaptor<InventoryOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(InventoryOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(InventoryTopicConstants.INVENTORY_RESERVATION_FAILED);
        assertThat(outboxCaptor.getValue().getPayload()).contains("Insufficient stock for SKU SKU-B");

        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void skipsDuplicateReserveEventIdempotently() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        boolean result = handler.handle(new ReserveStockCommand(
                eventId,
                orderId,
                List.of(new InventoryItemQuantity("SKU-A", 1)),
                "corr-dup"
        ));

        assertThat(result).isTrue();
        verify(lockService, never()).executeWithLocks(anyCollection(), any(Supplier.class));
    }

    private void stubLockService() {
        doAnswer(invocation -> {
            Supplier<?> supplier = invocation.getArgument(1);
            return supplier.get();
        }).when(lockService).executeWithLocks(anyCollection(), any(Supplier.class));
    }
}
