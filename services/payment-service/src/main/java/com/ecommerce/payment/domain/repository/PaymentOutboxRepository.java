package com.ecommerce.payment.domain.repository;

import com.ecommerce.common.outbox.OutboxStatus;
import com.ecommerce.payment.domain.model.PaymentOutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for transactional outbox events awaiting Kafka dispatch.
 */
public interface PaymentOutboxRepository extends JpaRepository<PaymentOutboxEvent, UUID> {

    List<PaymentOutboxEvent> findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus status);
}
