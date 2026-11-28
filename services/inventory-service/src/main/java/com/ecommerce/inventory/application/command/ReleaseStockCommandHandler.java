package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.ProcessedEvent;
import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import com.ecommerce.inventory.domain.model.StockReservation;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.ProcessedEventRepository;
import com.ecommerce.inventory.domain.repository.StockLedgerRepository;
import com.ecommerce.inventory.domain.repository.StockReservationRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import com.ecommerce.inventory.infrastructure.messaging.InventoryTopicConstants;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Releases {@code RESERVED} stock back to {@code available_qty} and emits {@code inventory.stock.changed}.
 */
@Component
public class ReleaseStockCommandHandler {

    private final InventoryWriteRepository inventoryWriteRepository;
    private final StockReservationRepository stockReservationRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final InventoryOutboxSupport outboxSupport;
    private final RedissonLockService lockService;
    private final InventoryTransactionRunner txRunner;

    public ReleaseStockCommandHandler(
            InventoryWriteRepository inventoryWriteRepository,
            StockReservationRepository stockReservationRepository,
            StockLedgerRepository stockLedgerRepository,
            ProcessedEventRepository processedEventRepository,
            InventoryOutboxSupport outboxSupport,
            RedissonLockService lockService,
            InventoryTransactionRunner txRunner
    ) {
        this.inventoryWriteRepository = inventoryWriteRepository;
        this.stockReservationRepository = stockReservationRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxSupport = outboxSupport;
        this.lockService = lockService;
        this.txRunner = txRunner;
    }

    public void handle(ReleaseStockCommand command) {
        if (command.orderId() == null) {
            throw new InvalidInventoryStateException("MISSING_ORDER_ID", "orderId is required for stock release");
        }
        if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
            return;
        }

        List<String> lockSkus = ReservationLockTargetResolver.resolveLockSkus(
                command.orderId(),
                command.items(),
                stockReservationRepository
        );
        lockService.executeWithLocks(lockSkus, () -> txRunner.runInTransaction(() -> {
            if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
                return;
            }

            List<StockReservation> reservedRows = stockReservationRepository.findByOrderId(command.orderId())
                    .stream()
                    .filter(StockReservation::isReserved)
                    .toList();

            if (!reservedRows.isEmpty()) {
                List<String> skus = reservedRows.stream().map(StockReservation::getSku).distinct().toList();
                Map<String, InventoryItem> itemsBySku = inventoryWriteRepository.findBySkuIn(skus)
                        .stream()
                        .collect(Collectors.toMap(InventoryItem::getSku, Function.identity()));

                String ledgerReason = formatReleaseReason(command.reason());
                for (StockReservation reservation : reservedRows) {
                    InventoryItem item = itemsBySku.get(reservation.getSku());
                    if (item != null) {
                        item.releaseReserved(reservation.getQuantity());
                        inventoryWriteRepository.save(item);
                        outboxSupport.enqueueStockChanged(item, command.correlationId());
                    }
                    reservation.markReleased();
                    stockReservationRepository.save(reservation);
                    stockLedgerRepository.save(new StockLedgerEntry(
                            UUID.randomUUID(),
                            reservation.getSku(),
                            reservation.getQuantity(),
                            ledgerReason,
                            command.orderId().toString()
                    ));
                }
            }

            if (command.eventId() != null) {
                processedEventRepository.save(
                        new ProcessedEvent(command.eventId(), InventoryTopicConstants.INVENTORY_RELEASE_CMD)
                );
            }
        }));
    }

    private String formatReleaseReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "RELEASE";
        }
        String value = "RELEASE:" + reason.trim();
        return value.length() > 100 ? value.substring(0, 100) : value;
    }
}
