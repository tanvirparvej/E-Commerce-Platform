package com.ecommerce.auth.domain.repository;

import com.ecommerce.auth.domain.model.AuthOutboxEvent;
import com.ecommerce.common.outbox.OutboxStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for polling and updating transactional outbox events.
 */
public interface AuthOutboxRepository extends JpaRepository<AuthOutboxEvent, UUID> {

    List<AuthOutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxStatus status, Pageable pageable);
}
