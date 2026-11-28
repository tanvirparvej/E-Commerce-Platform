package com.ecommerce.payment.api.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-side DTO returned for payment lookups by orderId.
 */
public record PaymentResponse(
        UUID id,
        UUID orderId,
        UUID userId,
        long amountCents,
        String currency,
        String provider,
        String providerTxId,
        String status,
        String failureReason,
        Instant createdAt,
        Instant updatedAt,
        List<PaymentLedgerEntryResponse> ledgerEntries
) {
}
