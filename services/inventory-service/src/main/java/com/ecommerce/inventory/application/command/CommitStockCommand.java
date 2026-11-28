package com.ecommerce.inventory.application.command;

import com.ecommerce.inventory.infrastructure.messaging.InventoryEventPayloads.InventoryItemQuantity;

import java.util.List;
import java.util.UUID;

/**
 * Command to commit reserved stock for a confirmed order.
 */
public record CommitStockCommand(
        UUID eventId,
        UUID orderId,
        List<InventoryItemQuantity> items,
        String correlationId
) {
}
