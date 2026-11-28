package com.ecommerce.payment.domain.model;

import com.ecommerce.payment.domain.exception.InvalidPaymentStateException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable double-entry ledger line item tied to a payment transaction.
 */
@Entity
@Table(name = "payment_ledger")
public class PaymentLedgerEntry {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, updatable = false, length = 20)
    private LedgerEntryType entryType;

    @Column(name = "account", nullable = false, updatable = false, length = 64)
    private String account;

    @Column(name = "amount_cents", nullable = false, updatable = false)
    private long amountCents;

    @Column(name = "currency", nullable = false, updatable = false, length = 10)
    private String currency;

    @Column(name = "description", updatable = false, length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PaymentLedgerEntry() {
    }

    public PaymentLedgerEntry(
            UUID paymentId,
            LedgerEntryType entryType,
            String account,
            long amountCents,
            String currency,
            String description
    ) {
        if (paymentId == null || entryType == null || account == null || account.isBlank()) {
            throw new InvalidPaymentStateException("INVALID_LEDGER_ENTRY", "paymentId, entryType, and account are required");
        }
        if (amountCents <= 0) {
            throw new InvalidPaymentStateException("INVALID_LEDGER_AMOUNT", "Ledger entry amountCents must be positive");
        }
        this.id = UUID.randomUUID();
        this.paymentId = paymentId;
        this.entryType = entryType;
        this.account = account.trim();
        this.amountCents = amountCents;
        this.currency = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "USD";
        this.description = description;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public LedgerEntryType getEntryType() {
        return entryType;
    }

    public String getAccount() {
        return account;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
