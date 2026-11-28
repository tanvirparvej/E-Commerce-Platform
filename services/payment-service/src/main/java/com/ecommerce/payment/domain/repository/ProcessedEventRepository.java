package com.ecommerce.payment.domain.repository;

import com.ecommerce.payment.domain.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for consumer idempotency tracking via processed_events.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
