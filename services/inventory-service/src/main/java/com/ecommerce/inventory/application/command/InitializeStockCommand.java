package com.ecommerce.inventory.application.command;

import java.util.List;
import java.util.UUID;

/**
 * Command to idempotently initialize inventory records for newly created catalog SKUs.
 */
public record InitializeStockCommand(
        UUID eventId,
        List<String> skus,
        String warehouseCode,
        String correlationId
) {
}
