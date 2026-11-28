package com.ecommerce.catalog.infrastructure.messaging;

public final class CatalogTopicConstants {

    public static final String SERVICE_NAME = "catalog-service";
    public static final String PRODUCT_CREATED = "catalog.product.created";
    public static final String PRODUCT_UPDATED = "catalog.product.updated";
    public static final String SKU_PRICE_CHANGED = "catalog.sku.price-changed";
    public static final String INVENTORY_STOCK_CHANGED = "inventory.stock.changed";

    private CatalogTopicConstants() {
    }
}
