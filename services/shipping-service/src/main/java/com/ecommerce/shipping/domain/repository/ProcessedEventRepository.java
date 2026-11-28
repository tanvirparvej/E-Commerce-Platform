package com.ecommerce.shipping.domain.repository;

import com.ecommerce.shipping.domain.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for idempotent Kafka event deduplication.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
