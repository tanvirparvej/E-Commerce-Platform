package com.ecommerce.order.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * CQRS read-side projection entity mapped to order_summary_view.
 */
@Entity
@Table(name = "order_summary_view")
public class OrderSummaryView {

    @Id
    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private OrderStatus status;

    @Column(name = "item_count", nullable = false)
    private int itemCount;

    @Column(name = "total_cents", nullable = false)
    private long totalCents;

    @Column(name = "primary_item_name", nullable = false, length = 255)
    private String primaryItemName;

    @Column(name = "primary_item_image", length = 1024)
    private String primaryItemImage;

    @Column(name = "tracking_number", length = 100)
    private String trackingNumber;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OrderSummaryView() {
    }

    public OrderSummaryView(
            UUID orderId,
            String orderNumber,
            UUID userId,
            OrderStatus status,
            int itemCount,
            long totalCents,
            String primaryItemName,
            String primaryItemImage,
            String trackingNumber,
            Instant createdAt
    ) {
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.status = status;
        this.itemCount = itemCount;
        this.totalCents = totalCents;
        this.primaryItemName = primaryItemName;
        this.primaryItemImage = primaryItemImage;
        this.trackingNumber = trackingNumber;
        this.createdAt = createdAt;
    }

    public void updateStatus(OrderStatus newStatus) {
        this.status = newStatus;
    }

    public void updateStatusAndTracking(OrderStatus newStatus, String trackingNumber) {
        this.status = newStatus;
        if (trackingNumber != null && !trackingNumber.isBlank()) {
            this.trackingNumber = trackingNumber;
        }
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public UUID getUserId() {
        return userId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public int getItemCount() {
        return itemCount;
    }

    public long getTotalCents() {
        return totalCents;
    }

    public String getPrimaryItemName() {
        return primaryItemName;
    }

    public String getPrimaryItemImage() {
        return primaryItemImage;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
