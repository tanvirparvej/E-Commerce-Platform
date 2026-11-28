package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.ProcessedEvent;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.ProcessedEventRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InitializeStockCommandHandlerTest {

    @Mock
    private InventoryWriteRepository inventoryWriteRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private RedissonLockService lockService;

    private InitializeStockCommandHandler handler;

    @BeforeEach
    void setUp() {
        handler = new InitializeStockCommandHandler(
                inventoryWriteRepository,
                processedEventRepository,
                lockService,
                new InventoryTransactionRunner()
        );
    }

    @Test
    void initializesNewSkusWithZeroQuantitiesIdempotently() {
        UUID eventId = UUID.randomUUID();
        InventoryItem existing = new InventoryItem(UUID.randomUUID(), "SKU-EXIST", "DEFAULT", 10, 0);

        when(processedEventRepository.existsById(eventId)).thenReturn(false);
        stubLockService();
        when(inventoryWriteRepository.findBySkuIn(List.of("SKU-EXIST", "SKU-NEW"))).thenReturn(List.of(existing));

        handler.handle(new InitializeStockCommand(eventId, List.of("SKU-EXIST", "SKU-NEW", "SKU-NEW"), "WH-1", "corr-1"));

        ArgumentCaptor<InventoryItem> itemCaptor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryWriteRepository).save(itemCaptor.capture());
        InventoryItem created = itemCaptor.getValue();
        assertThat(created.getSku()).isEqualTo("SKU-NEW");
        assertThat(created.getWarehouseCode()).isEqualTo("WH-1");
        assertThat(created.getAvailableQty()).isZero();
        assertThat(created.getReservedQty()).isZero();

        ArgumentCaptor<ProcessedEvent> processedCaptor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(processedCaptor.capture());
        assertThat(processedCaptor.getValue().getEventId()).isEqualTo(eventId);
    }

    @Test
    void skipsAlreadyProcessedEvent() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        handler.handle(new InitializeStockCommand(eventId, List.of("SKU-1"), "DEFAULT", "corr-1"));

        verify(lockService, never()).executeWithLocks(anyCollection(), any(Runnable.class));
        verify(inventoryWriteRepository, never()).save(any());
    }

    private void stubLockService() {
        doAnswer(invocation -> {
            Runnable runnable = invocation.getArgument(1);
            runnable.run();
            return null;
        }).when(lockService).executeWithLocks(anyCollection(), any(Runnable.class));
    }
}
