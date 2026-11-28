package com.ecommerce.inventory.application.query;

import java.util.List;

/**
 * Query to fetch live availability for a batch of SKUs (used by storefront-bff and cart-service).
 */
public record GetBatchSkuAvailabilityQuery(List<String> skus) {
}
