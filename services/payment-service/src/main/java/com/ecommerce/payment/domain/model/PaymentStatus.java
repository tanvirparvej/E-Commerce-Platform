package com.ecommerce.payment.domain.model;

/**
 * Lifecycle statuses for a payment aggregate.
 */
public enum PaymentStatus {
    PENDING,
    SUCCEEDED,
    FAILED,
    REFUNDED
}
