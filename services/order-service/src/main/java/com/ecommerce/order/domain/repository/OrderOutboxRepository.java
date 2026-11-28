package com.ecommerce.order.domain.repository;

import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.order.domain.model.OrderOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for transactional outbox events awaiting Kafka publication.
 */
public interface OrderOutboxRepository extends JpaRepository<OrderOutboxEvent, UUID> {

    List<OrderOutboxEvent> findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus status);
}
