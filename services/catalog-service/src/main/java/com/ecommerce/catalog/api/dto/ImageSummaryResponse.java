package com.ecommerce.catalog.api.dto;

import java.util.UUID;

public record ImageSummaryResponse(
        UUID imageId,
        String url,
        String altText,
        int sortOrder,
        boolean primary
) {
}
