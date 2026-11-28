package com.ecommerce.inventory.domain.repository;

import com.ecommerce.inventory.domain.model.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for idempotently tracking processed Kafka events.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
