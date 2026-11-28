package com.ecommerce.order.domain.repository;

import com.ecommerce.order.domain.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository tracking consumed Kafka event IDs for idempotency.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
