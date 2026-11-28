package com.ecommerce.inventory.application.command;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.inventory.api.dto.InventoryAdjustmentResponse;
import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import com.ecommerce.inventory.domain.exception.InventoryNotFoundException;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.StockLedgerRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Adjusts available stock for a SKU under a Redisson distributed lock,
 * appends a {@code stock_ledger} entry, and enqueues an {@code inventory.stock.changed} outbox event.
 */
@Component
public class AdjustStockCommandHandler {

    private final InventoryWriteRepository inventoryWriteRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final InventoryOutboxSupport outboxSupport;
    private final RedissonLockService lockService;
    private final InventoryTransactionRunner txRunner;

    public AdjustStockCommandHandler(
            InventoryWriteRepository inventoryWriteRepository,
            StockLedgerRepository stockLedgerRepository,
            InventoryOutboxSupport outboxSupport,
            RedissonLockService lockService,
            InventoryTransactionRunner txRunner
    ) {
        this.inventoryWriteRepository = inventoryWriteRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.outboxSupport = outboxSupport;
        this.lockService = lockService;
        this.txRunner = txRunner;
    }

    public InventoryAdjustmentResponse handle(AdjustStockCommand command) {
        if (command.sku() == null || command.sku().isBlank()) {
            throw new InvalidInventoryStateException("INVALID_SKU", "SKU must not be blank");
        }
        if (command.delta() == 0) {
            throw new InvalidInventoryStateException("INVALID_STOCK_DELTA", "Stock adjustment delta must not be zero");
        }
        if (command.reason() == null || command.reason().isBlank()) {
            throw new InvalidInventoryStateException("INVALID_REASON", "Adjustment reason is required");
        }

        String sku = command.sku().trim();
        String reason = command.reason().trim();
        String referenceId = command.referenceId() != null ? command.referenceId().trim() : null;

        return lockService.executeWithLock(sku, () -> txRunner.runInTransaction(() -> {
            InventoryItem item = inventoryWriteRepository.findBySku(sku).orElse(null);
            if (item == null) {
                if (command.delta() < 0) {
                    throw new InventoryNotFoundException(sku);
                }
                item = new InventoryItem(
                        UUID.randomUUID(),
                        sku,
                        command.warehouseCode(),
                        command.delta(),
                        0
                );
            } else {
                item.updateWarehouseCodeIfProvided(command.warehouseCode());
                item.adjustAvailable(command.delta());
            }

            InventoryItem saved = inventoryWriteRepository.save(item);
            stockLedgerRepository.save(new StockLedgerEntry(
                    UUID.randomUUID(),
                    sku,
                    command.delta(),
                    reason,
                    referenceId
            ));
            outboxSupport.enqueueStockChanged(saved, CorrelationIdConstants.currentOrGenerate());

            return new InventoryAdjustmentResponse(
                    saved.getSku(),
                    saved.getWarehouseCode(),
                    saved.getAvailableQty(),
                    saved.getReservedQty(),
                    saved.isInStock(),
                    command.delta(),
                    reason,
                    referenceId
            );
        }));
    }
}
