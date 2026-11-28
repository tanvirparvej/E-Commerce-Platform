package com.ecommerce.order.domain.repository;

import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.domain.model.OrderSummaryView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

/**
 * CQRS read-side repository querying the denormalized order_summary_view projection.
 */
public interface OrderReadRepository extends JpaRepository<OrderSummaryView, UUID>, JpaSpecificationExecutor<OrderSummaryView> {

    Page<OrderSummaryView> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<OrderSummaryView> findByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, OrderStatus status, Pageable pageable);
}
