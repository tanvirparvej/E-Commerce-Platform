package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.domain.model.StockReservation;
import com.ecommerce.inventory.domain.repository.StockReservationRepository;
import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;

import java.util.List;
import java.util.UUID;

/**
 * Shared helper for resolving distinct SKU lock targets from saga commands or stored order reservations.
 */
final class ReservationLockTargetResolver {

    private ReservationLockTargetResolver() {
    }

    static List<String> resolveLockSkus(
            UUID orderId,
            List<InventoryItemQuantity> items,
            StockReservationRepository reservationRepository
    ) {
        if (items != null && !items.isEmpty()) {
            return items.stream()
                    .map(InventoryItemQuantity::sku)
                    .filter(sku -> sku != null && !sku.isBlank())
                    .map(String::trim)
                    .distinct()
                    .toList();
        }
        return reservationRepository.findByOrderId(orderId).stream()
                .map(StockReservation::getSku)
                .distinct()
                .toList();
    }
}
