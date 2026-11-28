package com.ecommerce.order.domain.repository;

import com.ecommerce.order.domain.model.OrderSagaState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for persisting Saga orchestration state per order.
 */
public interface OrderSagaStateRepository extends JpaRepository<OrderSagaState, UUID> {
}
