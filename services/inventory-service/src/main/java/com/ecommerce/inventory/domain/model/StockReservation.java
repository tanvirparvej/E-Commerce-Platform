package com.ecommerce.inventory.domain.model;

import com.ecommerce.inventory.domain.exception.InvalidInventoryStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * Time-bound stock reservation tied to an order and SKU.
 */
@Entity
@Table(
        name = "stock_reservations",
        uniqueConstraints = @UniqueConstraint(name = "uq_stock_reservations_order_sku", columnNames = {"order_id", "sku"})
)
public class StockReservation {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "sku", nullable = false, updatable = false, length = 120)
    private String sku;

    @Column(name = "quantity", nullable = false, updatable = false)
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected StockReservation() {
    }

    public StockReservation(UUID id, UUID orderId, String sku, int quantity, Instant expiresAt) {
        if (quantity <= 0) {
            throw new InvalidInventoryStateException("INVALID_QUANTITY", "Reservation quantity must be positive");
        }
        Instant now = Instant.now();
        this.id = id != null ? id : UUID.randomUUID();
        this.orderId = orderId;
        this.sku = sku;
        this.quantity = quantity;
        this.status = ReservationStatus.RESERVED;
        this.expiresAt = expiresAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isReserved() {
        return status == ReservationStatus.RESERVED;
    }

    public boolean isExpiredAt(Instant now) {
        return status == ReservationStatus.RESERVED && expiresAt.isBefore(now);
    }

    public void markCommitted() {
        ensureReserved("commit");
        this.status = ReservationStatus.COMMITTED;
        this.updatedAt = Instant.now();
    }

    public void markReleased() {
        ensureReserved("release");
        this.status = ReservationStatus.RELEASED;
        this.updatedAt = Instant.now();
    }

    public void markExpired() {
        ensureReserved("expire");
        this.status = ReservationStatus.EXPIRED;
        this.updatedAt = Instant.now();
    }

    private void ensureReserved(String action) {
        if (this.status != ReservationStatus.RESERVED) {
            throw new InvalidInventoryStateException(
                    "INVALID_RESERVATION_STATE",
                    "Cannot " + action + " reservation in status " + this.status + " for order=" + orderId + ", sku=" + sku
            );
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getSku() {
        return sku;
    }

    public int getQuantity() {
        return quantity;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
