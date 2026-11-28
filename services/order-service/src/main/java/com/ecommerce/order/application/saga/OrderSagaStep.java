package com.ecommerce.order.application.saga;

/**
 * Discrete states of the orchestrated checkout Saga.
 */
public enum OrderSagaStep {
    ORDER_CREATED,
    INVENTORY_RESERVATION_PENDING,
    INVENTORY_RESERVED,
    PAYMENT_AUTHORIZATION_PENDING,
    PAYMENT_SUCCEEDED,
    FULFILLMENT_PENDING,
    SHIPPED,
    DELIVERED,
    COMPENSATING_INVENTORY,
    COMPENSATING_PAYMENT,
    COMPLETED,
    CANCELLED,
    FAILED_OUT_OF_STOCK,
    FAILED_PAYMENT
}
