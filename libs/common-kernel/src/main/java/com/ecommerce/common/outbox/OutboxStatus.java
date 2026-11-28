package com.ecommerce.common.outbox;

/**
 * Delivery status of a transactional outbox row.
 */
public enum OutboxStatus {
    PENDING,
    SENT,
    FAILED
}
