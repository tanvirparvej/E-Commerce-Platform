package com.ecommerce.inventory.infrastructure.messaging;

import java.util.List;
import java.util.UUID;

/**
 * Typed Kafka command and event payloads consumed and emitted by inventory-service.
 */
public final class InventoryEventPayloads {

    private InventoryEventPayloads() {
    }

    public record ProductCreatedPayload(
            UUID productId,
            String slug,
            String name,
            UUID categoryId,
            UUID brandId,
            String status,
            List<SkuEventSummary> skus
    ) {
        public record SkuEventSummary(
                UUID variantId,
                String sku,
                long priceCents,
                String currency
        ) {
        }
    }

    public record InventoryItemQuantity(
            String sku,
            int quantity
    ) {
    }

    public record InventoryReserveCmdPayload(
            UUID orderId,
            UUID userId,
            List<InventoryItemQuantity> items
    ) {
    }

    public record InventoryCommitCmdPayload(
            UUID orderId,
            List<InventoryItemQuantity> items
    ) {
    }

    public record InventoryReleaseCmdPayload(
            UUID orderId,
            String reason,
            List<InventoryItemQuantity> items
    ) {
    }

    public record InventoryReservedEventPayload(
            UUID orderId
    ) {
    }

    public record InventoryReservationFailedEventPayload(
            UUID orderId,
            String reason
    ) {
    }

    public record InventoryStockChangedPayload(
            String sku,
            Integer availableQty,
            Boolean inStock
    ) {
    }
}
