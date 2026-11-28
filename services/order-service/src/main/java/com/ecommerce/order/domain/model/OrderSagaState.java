package com.ecommerce.order.domain.model;

import com.ecommerce.order.application.saga.OrderSagaStep;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Persistent state of the orchestrated checkout Saga for an order.
 */
@Entity
@Table(name = "order_saga_state")
public class OrderSagaState {

    @Id
    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_step", nullable = false, length = 60)
    private OrderSagaStep currentStep;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected OrderSagaState() {
    }

    public OrderSagaState(UUID orderId, OrderSagaStep currentStep, String payload) {
        this.orderId = orderId;
        this.currentStep = currentStep;
        this.payload = payload;
        this.updatedAt = Instant.now();
    }

    public void transitionTo(OrderSagaStep nextStep, String updatedPayload) {
        this.currentStep = nextStep;
        if (updatedPayload != null) {
            this.payload = updatedPayload;
        }
        this.updatedAt = Instant.now();
    }

    public UUID getOrderId() {
        return orderId;
    }

    public OrderSagaStep getCurrentStep() {
        return currentStep;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
