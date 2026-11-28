package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentSummaryDto(
        UUID id,
        UUID orderId,
        long amountCents,
        String currency,
        String provider,
        String providerTxId,
        String status,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {
}
