package com.ecommerce.bff.storefront.infrastructure.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CategoryNodeDto(
        UUID id,
        String name,
        String slug,
        String path,
        int sortOrder,
        List<CategoryNodeDto> children
) {
}
