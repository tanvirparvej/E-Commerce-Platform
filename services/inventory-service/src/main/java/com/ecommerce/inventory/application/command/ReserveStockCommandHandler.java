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
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryReservationFailedEventPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryReservedEventPayload;
import com.ecommerce.inventory.infrastructure.messaging.InventoryTopicConstants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Atomically reserves stock across all requested SKUs for an order under Redisson SKU locks.
 * Emits {@code inventory.reserved} (+ {@code inventory.stock.changed}) on success,
 * or {@code inventory.reservation_failed} if any SKU lacks sufficient available stock.
 */
@Component
public class ReserveStockCommandHandler {

    private final InventoryWriteRepository inventoryWriteRepository;
    private final StockReservationRepository stockReservationRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final InventoryOutboxSupport outboxSupport;
    private final RedissonLockService lockService;
    private final InventoryTransactionRunner txRunner;
    private final long reservationTtlMinutes;

    public ReserveStockCommandHandler(
            InventoryWriteRepository inventoryWriteRepository,
            StockReservationRepository stockReservationRepository,
            StockLedgerRepository stockLedgerRepository,
            ProcessedEventRepository processedEventRepository,
            InventoryOutboxSupport outboxSupport,
            RedissonLockService lockService,
            InventoryTransactionRunner txRunner,
            @Value("${inventory.reservation.ttl-minutes:15}") long reservationTtlMinutes
    ) {
        this.inventoryWriteRepository = inventoryWriteRepository;
        this.stockReservationRepository = stockReservationRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxSupport = outboxSupport;
        this.lockService = lockService;
        this.txRunner = txRunner;
        this.reservationTtlMinutes = reservationTtlMinutes;
    }

    public boolean handle(ReserveStockCommand command) {
        if (command.orderId() == null) {
            throw new InvalidInventoryStateException("MISSING_ORDER_ID", "orderId is required for stock reservation");
        }
        if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
            return true;
        }

        Map<String, Integer> requestedBySku = aggregateQuantities(command.items());
        if (requestedBySku.isEmpty()) {
            return failReservation(command, "Reservation command contains no items");
        }

        return lockService.executeWithLocks(requestedBySku.keySet(), () -> txRunner.runInTransaction(() -> {
            if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
                return true;
            }

            List<StockReservation> existingReservations = stockReservationRepository.findByOrderId(command.orderId());
            if (!existingReservations.isEmpty()) {
                boolean alreadyReserved = existingReservations.stream()
                        .allMatch(res -> res.getStatus() == ReservationStatus.RESERVED);
                if (alreadyReserved && existingReservations.size() == requestedBySku.size()) {
                    recordProcessed(command.eventId());
                    return true;
                }
                return recordFailureInTx(
                        command,
                        "Reservations already exist for order " + command.orderId() + " in non-reusable state"
                );
            }

            Map<String, InventoryItem> itemsBySku = inventoryWriteRepository.findBySkuIn(requestedBySku.keySet())
                    .stream()
                    .collect(Collectors.toMap(InventoryItem::getSku, Function.identity()));

            String failureReason = validateAllAvailable(requestedBySku, itemsBySku);
            if (failureReason != null) {
                return recordFailureInTx(command, failureReason);
            }

            Instant expiresAt = Instant.now().plus(reservationTtlMinutes, ChronoUnit.MINUTES);
            for (Map.Entry<String, Integer> entry : requestedBySku.entrySet()) {
                String sku = entry.getKey();
                int qty = entry.getValue();
                InventoryItem item = itemsBySku.get(sku);
                item.reserve(qty);
                inventoryWriteRepository.save(item);

                stockReservationRepository.save(new StockReservation(
                        UUID.randomUUID(),
                        command.orderId(),
                        sku,
                        qty,
                        expiresAt
                ));
                stockLedgerRepository.save(new StockLedgerEntry(
                        UUID.randomUUID(),
                        sku,
                        -qty,
                        "RESERVATION",
                        command.orderId().toString()
                ));
                outboxSupport.enqueueStockChanged(item, command.correlationId());
            }

            outboxSupport.enqueueEvent(
                    "InventoryReservation",
                    command.orderId().toString(),
                    InventoryTopicConstants.INVENTORY_RESERVED,
                    new InventoryReservedEventPayload(command.orderId()),
                    command.correlationId()
            );
            recordProcessed(command.eventId());
            return true;
        }));
    }

    private boolean failReservation(ReserveStockCommand command, String reason) {
        return txRunner.runInTransaction(() -> {
            if (command.eventId() != null && processedEventRepository.existsById(command.eventId())) {
                return false;
            }
            return recordFailureInTx(command, reason);
        });
    }

    private boolean recordFailureInTx(ReserveStockCommand command, String reason) {
        outboxSupport.enqueueEvent(
                "InventoryReservation",
                command.orderId().toString(),
                InventoryTopicConstants.INVENTORY_RESERVATION_FAILED,
                new InventoryReservationFailedEventPayload(command.orderId(), reason),
                command.correlationId()
        );
        recordProcessed(command.eventId());
        return false;
    }

    private void recordProcessed(UUID eventId) {
        if (eventId != null) {
            processedEventRepository.save(new ProcessedEvent(eventId, InventoryTopicConstants.INVENTORY_RESERVE_CMD));
        }
    }

    private String validateAllAvailable(Map<String, Integer> requestedBySku, Map<String, InventoryItem> itemsBySku) {
        for (Map.Entry<String, Integer> entry : requestedBySku.entrySet()) {
            String sku = entry.getKey();
            int qty = entry.getValue();
            if (qty <= 0) {
                return "Invalid quantity requested for SKU " + sku + ": " + qty;
            }
            InventoryItem item = itemsBySku.get(sku);
            if (item == null) {
                return "SKU not found in inventory: " + sku;
            }
            if (!item.canReserve(qty)) {
                return "Insufficient stock for SKU " + sku
                        + ": requested=" + qty + ", available=" + item.getAvailableQty();
            }
        }
        return null;
    }

    private Map<String, Integer> aggregateQuantities(List<InventoryItemQuantity> items) {
        Map<String, Integer> aggregated = new LinkedHashMap<>();
        if (items == null) {
            return aggregated;
        }
        for (InventoryItemQuantity item : items) {
            if (item == null || item.sku() == null || item.sku().isBlank()) {
                continue;
            }
            String sku = item.sku().trim();
            aggregated.merge(sku, item.quantity(), Integer::sum);
        }
        return aggregated;
    }
}
