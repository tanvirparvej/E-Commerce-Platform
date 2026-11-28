package com.ecommerce.inventory.application.query;

/**
 * Query to fetch live availability for a single SKU.
 */
public record GetSkuAvailabilityQuery(String sku) {
}
