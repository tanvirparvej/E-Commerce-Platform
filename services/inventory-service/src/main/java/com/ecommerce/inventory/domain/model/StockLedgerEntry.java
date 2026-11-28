package com.ecommerce.inventory.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable audit ledger entry recording every stock quantity mutation.
 */
@Entity
@Table(name = "stock_ledger")
public class StockLedgerEntry {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sku", nullable = false, updatable = false, length = 120)
    private String sku;

    @Column(name = "delta", nullable = false, updatable = false)
    private int delta;

    @Column(name = "reason", nullable = false, updatable = false, length = 100)
    private String reason;

    @Column(name = "reference_id", updatable = false, length = 120)
    private String referenceId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StockLedgerEntry() {
    }

    public StockLedgerEntry(UUID id, String sku, int delta, String reason, String referenceId) {
        this.id = id != null ? id : UUID.randomUUID();
        this.sku = sku;
        this.delta = delta;
        this.reason = reason;
        this.referenceId = referenceId;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public int getDelta() {
        return delta;
    }

    public String getReason() {
        return reason;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
