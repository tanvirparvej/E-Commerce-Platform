package com.ecommerce.catalog.application.query;

public record SearchProductsQuery(
        String q,
        String category,
        String brand,
        Long minPriceCents,
        Long maxPriceCents,
        String sort,
        int page,
        int size
) {
}
