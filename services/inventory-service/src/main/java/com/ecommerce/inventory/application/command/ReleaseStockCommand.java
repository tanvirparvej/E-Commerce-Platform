package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;

import java.util.List;
import java.util.UUID;

/**
 * Compensating command to release reserved stock back to available stock for a cancelled/failed order.
 */
public record ReleaseStockCommand(
        UUID eventId,
        UUID orderId,
        String reason,
        List<InventoryItemQuantity> items,
        String correlationId
) {
}
