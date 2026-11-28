package com.ecommerce.inventory.domain.repository;

import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.inventory.domain.model.InventoryOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for pending {@link InventoryOutboxEvent} rows.
 */
public interface InventoryOutboxRepository extends JpaRepository<InventoryOutboxEvent, UUID> {

    List<InventoryOutboxEvent> findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus status);
}
