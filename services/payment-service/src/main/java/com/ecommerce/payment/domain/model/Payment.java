package com.ecommerce.payment.domain.model;

import com.ecommerce.payment.domain.exception.InvalidPaymentStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * Write-side Payment aggregate enforcing order-level uniqueness and status transitions.
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true, updatable = false)
    private UUID orderId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "provider", nullable = false, length = 50)
    private String provider;

    @Column(name = "provider_tx_id", length = 150)
    private String providerTxId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private PaymentStatus status;

    @Column(name = "idempotency_key", nullable = false, unique = true, updatable = false, length = 150)
    private String idempotencyKey;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Payment() {
    }

    public Payment(
            UUID orderId,
            UUID userId,
            long amountCents,
            String currency,
            String provider,
            String idempotencyKey
    ) {
        if (orderId == null || userId == null) {
            throw new InvalidPaymentStateException("INVALID_PAYMENT_IDENTIFIERS", "orderId and userId are required");
        }
        if (amountCents < 0) {
            throw new InvalidPaymentStateException("INVALID_PAYMENT_AMOUNT", "amountCents must be non-negative");
        }
        Instant now = Instant.now();
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.userId = userId;
        this.amountCents = amountCents;
        this.currency = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "USD";
        this.provider = (provider != null && !provider.isBlank()) ? provider.trim().toUpperCase() : "MOCK";
        this.status = PaymentStatus.PENDING;
        this.idempotencyKey = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey.trim()
                : "authorize:" + orderId;
        // Leave version null so Spring Data JPA treats new entities with assigned UUID @Id as inserts.
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markSucceeded(String provider, String providerTxId) {
        if (status == PaymentStatus.SUCCEEDED) {
            return;
        }
        if (status != PaymentStatus.PENDING) {
            throw new InvalidPaymentStateException(
                    "INVALID_PAYMENT_TRANSITION",
                    "Cannot mark payment succeeded from status " + status
            );
        }
        if (provider != null && !provider.isBlank()) {
            this.provider = provider.trim().toUpperCase();
        }
        this.providerTxId = providerTxId;
        this.failureReason = null;
        this.status = PaymentStatus.SUCCEEDED;
        this.updatedAt = Instant.now();
    }

    public void markFailed(String provider, String reason) {
        if (status == PaymentStatus.FAILED) {
            return;
        }
        if (status != PaymentStatus.PENDING) {
            throw new InvalidPaymentStateException(
                    "INVALID_PAYMENT_TRANSITION",
                    "Cannot mark payment failed from status " + status
            );
        }
        if (provider != null && !provider.isBlank()) {
            this.provider = provider.trim().toUpperCase();
        }
        this.failureReason = (reason != null && !reason.isBlank()) ? reason.trim() : "PAYMENT_DECLINED";
        this.status = PaymentStatus.FAILED;
        this.updatedAt = Instant.now();
    }

    public void markRefunded(String reason) {
        if (status == PaymentStatus.REFUNDED) {
            return;
        }
        if (status != PaymentStatus.SUCCEEDED) {
            throw new InvalidPaymentStateException(
                    "INVALID_PAYMENT_REFUND",
                    "Only SUCCEEDED payments can be refunded (current status: " + status + ")"
            );
        }
        if (reason != null && !reason.isBlank()) {
            this.failureReason = reason.trim();
        }
        this.status = PaymentStatus.REFUNDED;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getUserId() {
        return userId;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderTxId() {
        return providerTxId;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
