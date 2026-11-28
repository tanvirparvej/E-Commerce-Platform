package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.ProcessedEvent;
import com.ecommerce.inventory.domain.model.ReservationStatus;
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
 * Permanently deducts {@code reserved_qty} and marks order reservations as {@code COMMITTED}.
 */
@Component
public class CommitStockCommandHandler {

    private final InventoryWriteRepository inventoryWriteRepository;
    private final StockReservationRepository stockReservationRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RedissonLockService lockService;
    private final InventoryTransactionRunner txRunner;

    public CommitStockCommandHandler(
            InventoryWriteRepository inventoryWriteRepository,
            StockReservationRepository stockReservationRepository,
            StockLedgerRepository stockLedgerRepository,
            ProcessedEventRepository processedEventRepository,
            RedissonLockService lockService,
            InventoryTransactionRunner txRunner
    ) {
        this.inventoryWriteRepository = inventoryWriteRepository;
        this.stockReservationRepository = stockReservationRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.processedEventRepository = processedEventRepository;
        this.lockService = lockService;
        this.txRunner = txRunner;
    }

    public void handle(CommitStockCommand command) {
        if (command.orderId() == null) {
            throw new InvalidInventoryStateException("MISSING_ORDER_ID", "orderId is required for stock commit");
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

                for (StockReservation reservation : reservedRows) {
                    InventoryItem item = itemsBySku.get(reservation.getSku());
                    if (item != null && reservation.getStatus() == ReservationStatus.RESERVED) {
                        item.commitReserved(reservation.getQuantity());
                        inventoryWriteRepository.save(item);
                    }
                    reservation.markCommitted();
                    stockReservationRepository.save(reservation);
                    stockLedgerRepository.save(new StockLedgerEntry(
                            UUID.randomUUID(),
                            reservation.getSku(),
                            0,
                            "COMMIT",
                            command.orderId().toString()
                    ));
                }
            }

            if (command.eventId() != null) {
                processedEventRepository.save(
                        new ProcessedEvent(command.eventId(), InventoryTopicConstants.INVENTORY_COMMIT_CMD)
                );
            }
        }));
    }
}
