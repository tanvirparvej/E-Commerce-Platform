package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;

import java.util.List;
import java.util.UUID;

/**
 * Command to atomically reserve stock for all SKUs in an order.
 */
public record ReserveStockCommand(
        UUID eventId,
        UUID orderId,
        List<InventoryItemQuantity> items,
        String correlationId
) {
}
