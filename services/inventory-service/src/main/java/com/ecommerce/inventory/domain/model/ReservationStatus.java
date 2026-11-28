package com.ecommerce.inventory.domain.model;

/**
 * Lifecycle states of a time-bound stock reservation for an order.
 */
public enum ReservationStatus {
    RESERVED,
    COMMITTED,
    RELEASED,
    EXPIRED
}
