package com.ecommerce.user.domain.repository;

import com.ecommerce.user.domain.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for tracking processed Kafka event IDs to guarantee consumer idempotency.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
