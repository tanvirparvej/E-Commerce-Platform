package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ImageSummaryDto(
        UUID imageId,
        String url,
        String altText,
        int sortOrder,
        boolean primary
) {
}
