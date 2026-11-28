package com.ecommerce.order.domain.model;

/**
 * Lifecycle statuses for an Order aggregate.
 */
public enum OrderStatus {
    PENDING,
    INVENTORY_RESERVED,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    CANCELLED_OUT_OF_STOCK,
    CANCELLED_PAYMENT_FAILED;

    public boolean isCancelled() {
        return this == CANCELLED
                || this == CANCELLED_OUT_OF_STOCK
                || this == CANCELLED_PAYMENT_FAILED;
    }

    public boolean isCancellable() {
        return this == PENDING
                || this == INVENTORY_RESERVED
                || this == CONFIRMED;
    }
}
