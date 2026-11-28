package com.ecommerce.cart.domain.repository;

import java.util.UUID;

/**
 * Tracks processed Kafka event IDs for idempotent consumption.
 */
public interface ProcessedEventRepository {

    /**
     * Attempts to atomically claim an event ID for processing.
     *
     * @return true if this event has not been processed before and is now claimed; false otherwise.
     */
    boolean claimEvent(UUID eventId);

    /**
     * Releases a previously claimed event ID if processing failed and should be retried.
     */
    void releaseEvent(UUID eventId);
}
