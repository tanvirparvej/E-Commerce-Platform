package com.ecommerce.notification.domain.repository;

import com.ecommerce.notification.domain.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for tracking processed Kafka event IDs to guarantee consumer idempotency.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
