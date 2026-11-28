package com.ecommerce.inventory.infrastructure.messaging;

/**
 * Kafka topic and service identity constants for inventory-service.
 */
public final class InventoryTopicConstants {

    public static final String SERVICE_NAME = "inventory-service";

    // Consumed topics
    public static final String CATALOG_PRODUCT_CREATED = "catalog.product.created";
    public static final String INVENTORY_RESERVE_CMD = "inventory.reserve.cmd";
    public static final String INVENTORY_COMMIT_CMD = "inventory.commit.cmd";
    public static final String INVENTORY_RELEASE_CMD = "inventory.release.cmd";

    // Produced topics
    public static final String INVENTORY_RESERVED = "inventory.reserved";
    public static final String INVENTORY_RESERVATION_FAILED = "inventory.reservation_failed";
    public static final String INVENTORY_STOCK_CHANGED = "inventory.stock.changed";

    private InventoryTopicConstants() {
    }
}
