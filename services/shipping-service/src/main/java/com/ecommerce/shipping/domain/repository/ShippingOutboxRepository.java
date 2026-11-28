package com.ecommerce.shipping.domain.repository;

import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.shipping.domain.model.ShippingOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for polling and updating transactional outbox records.
 */
public interface ShippingOutboxRepository extends JpaRepository<ShippingOutboxEvent, UUID> {

    List<ShippingOutboxEvent> findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus status);
}
