package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.api.dto.InventoryAdjustmentResponse;
import com.ecommerce.inventory.domain.exception.InsufficientStockException;
import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import com.ecommerce.inventory.domain.exception.InventoryNotFoundException;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import com.ecommerce.inventory.domain.repository.InventoryOutboxRepository;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.StockLedgerRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import com.ecommerce.inventory.infrastructure.messaging.InventoryTopicConstants;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdjustStockCommandHandlerTest {

    @Mock
    private InventoryWriteRepository inventoryWriteRepository;
    @Mock
    private StockLedgerRepository stockLedgerRepository;
    @Mock
    private InventoryOutboxRepository outboxRepository;
    @Mock
    private RedissonLockService lockService;

    private AdjustStockCommandHandler handler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        InventoryOutboxSupport outboxSupport = new InventoryOutboxSupport(outboxRepository, objectMapper);
        handler = new AdjustStockCommandHandler(
                inventoryWriteRepository,
                stockLedgerRepository,
                outboxSupport,
                lockService,
                new InventoryTransactionRunner()
        );
    }

    @Test
    void restocksExistingSkuAndWritesLedgerAndOutbox() {
        InventoryItem existing = new InventoryItem(UUID.randomUUID(), "SKU-100", "WH-A", 5, 2);
        stubLock("SKU-100");
        when(inventoryWriteRepository.findBySku("SKU-100")).thenReturn(Optional.of(existing));
        when(inventoryWriteRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryAdjustmentResponse response = handler.handle(
                new AdjustStockCommand("SKU-100", "WH-A", 15, "RESTOCK", "PO-99")
        );

        assertThat(response.availableQty()).isEqualTo(20);
        assertThat(response.reservedQty()).isEqualTo(2);
        assertThat(response.inStock()).isTrue();
        assertThat(response.delta()).isEqualTo(15);

        ArgumentCaptor<StockLedgerEntry> ledgerCaptor = ArgumentCaptor.forClass(StockLedgerEntry.class);
        verify(stockLedgerRepository).save(ledgerCaptor.capture());
        assertThat(ledgerCaptor.getValue().getDelta()).isEqualTo(15);
        assertThat(ledgerCaptor.getValue().getReferenceId()).isEqualTo("PO-99");

        ArgumentCaptor<InventoryOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(InventoryOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(InventoryTopicConstants.INVENTORY_STOCK_CHANGED);
    }

    @Test
    void initializesNewSkuWhenPositiveAdjustmentGivenForUnknownSku() {
        stubLock("SKU-NEW");
        when(inventoryWriteRepository.findBySku("SKU-NEW")).thenReturn(Optional.empty());
        when(inventoryWriteRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryAdjustmentResponse response = handler.handle(
                new AdjustStockCommand("SKU-NEW", "WH-NYC", 25, "INITIAL_COUNT", "INIT-1")
        );

        assertThat(response.sku()).isEqualTo("SKU-NEW");
        assertThat(response.warehouseCode()).isEqualTo("WH-NYC");
        assertThat(response.availableQty()).isEqualTo(25);
        assertThat(response.inStock()).isTrue();
    }

    @Test
    void rejectsNegativeAdjustmentResultingInNegativeAvailableQty() {
        InventoryItem existing = new InventoryItem(UUID.randomUUID(), "SKU-100", "WH-A", 3, 0);
        stubLock("SKU-100");
        when(inventoryWriteRepository.findBySku("SKU-100")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> handler.handle(new AdjustStockCommand("SKU-100", null, -5, "DAMAGE", null)))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void rejectsZeroDeltaAndNegativeAdjustmentOnUnknownSku() {
        assertThatThrownBy(() -> handler.handle(new AdjustStockCommand("SKU-100", null, 0, "NOOP", null)))
                .isInstanceOf(InvalidInventoryStateException.class);

        stubLock("SKU-MISSING");
        when(inventoryWriteRepository.findBySku("SKU-MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> handler.handle(new AdjustStockCommand("SKU-MISSING", null, -1, "DAMAGE", null)))
                .isInstanceOf(InventoryNotFoundException.class);
    }

    private void stubLock(String sku) {
        doAnswer(invocation -> {
            Supplier<?> supplier = invocation.getArgument(1);
            return supplier.get();
        }).when(lockService).executeWithLock(eq(sku), any(Supplier.class));
    }
}
