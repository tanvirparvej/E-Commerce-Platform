package com.ecommerce.inventory.infrastructure.messaging;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.inventory.application.command.InventoryOutboxSupport;
import com.ecommerce.inventory.application.command.InventoryTransactionRunner;
import com.ecommerce.inventory.domain.model.InventoryItem;
import com.ecommerce.inventory.domain.model.ReservationStatus;
import com.ecommerce.inventory.domain.model.StockLedgerEntry;
import com.ecommerce.inventory.domain.model.StockReservation;
import com.ecommerce.inventory.domain.repository.InventoryWriteRepository;
import com.ecommerce.inventory.domain.repository.StockLedgerRepository;
import com.ecommerce.inventory.domain.repository.StockReservationRepository;
import com.ecommerce.inventory.infrastructure.cache.RedissonLockService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Periodically sweeps {@code RESERVED} stock reservations past {@code expires_at}
 * and returns their quantities to {@code available_qty}.
 */
@Component
@ConditionalOnProperty(name = "inventory.reservation.sweeper-enabled", havingValue = "true", matchIfMissing = true)
public class ReservationExpirySweeper {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpirySweeper.class);

    private final StockReservationRepository stockReservationRepository;
    private final InventoryWriteRepository inventoryWriteRepository;
    private final StockLedgerRepository stockLedgerRepository;
    private final InventoryOutboxSupport outboxSupport;
    private final RedissonLockService lockService;
    private final InventoryTransactionRunner txRunner;

    public ReservationExpirySweeper(
            StockReservationRepository stockReservationRepository,
            InventoryWriteRepository inventoryWriteRepository,
            StockLedgerRepository stockLedgerRepository,
            InventoryOutboxSupport outboxSupport,
            RedissonLockService lockService,
            InventoryTransactionRunner txRunner
    ) {
        this.stockReservationRepository = stockReservationRepository;
        this.inventoryWriteRepository = inventoryWriteRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.outboxSupport = outboxSupport;
        this.lockService = lockService;
        this.txRunner = txRunner;
    }

    @Scheduled(fixedDelayString = "${inventory.reservation.sweeper-interval-ms:60000}")
    public void releaseExpiredReservations() {
        Instant now = Instant.now();
        List<StockReservation> expiredCandidates =
                stockReservationRepository.findByStatusAndExpiresAtBefore(ReservationStatus.RESERVED, now);

        for (StockReservation candidate : expiredCandidates) {
            try {
                expireSingleReservation(candidate.getId(), candidate.getSku());
            } catch (Exception ex) {
                log.error("Failed expiring stock reservation id={} sku={}", candidate.getId(), candidate.getSku(), ex);
            }
        }
    }

    private void expireSingleReservation(UUID reservationId, String sku) {
        lockService.executeWithLock(sku, () -> txRunner.runInTransaction(() -> {
            StockReservation reservation = stockReservationRepository.findById(reservationId).orElse(null);
            if (reservation == null || !reservation.isExpiredAt(Instant.now())) {
                return;
            }

            InventoryItem item = inventoryWriteRepository.findBySku(sku).orElse(null);
            if (item != null) {
                item.releaseReserved(reservation.getQuantity());
                inventoryWriteRepository.save(item);
                outboxSupport.enqueueStockChanged(item, CorrelationIdConstants.currentOrGenerate());
            }

            reservation.markExpired();
            stockReservationRepository.save(reservation);
            stockLedgerRepository.save(new StockLedgerEntry(
                    UUID.randomUUID(),
                    sku,
                    reservation.getQuantity(),
                    "RESERVATION_EXPIRED",
                    reservation.getOrderId().toString()
            ));
            log.info("Expired reservation id={} orderId={} sku={} qty={}",
                    reservation.getId(), reservation.getOrderId(), sku, reservation.getQuantity());
        }));
    }
}
