package com.ecommerce.payment.api.dto;

import com.ecommerce.payment.domain.model.LedgerEntryType;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-side DTO representing a single double-entry payment ledger line.
 */
public record PaymentLedgerEntryResponse(
        UUID id,
        LedgerEntryType entryType,
        String account,
        long amountCents,
        String currency,
        String description,
        Instant createdAt
) {
}
