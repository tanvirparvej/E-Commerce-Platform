package com.ecommerce.cart.infrastructure.client;

import java.util.List;

/**
 * Request body sent to catalog-service batch SKU lookup endpoint.
 */
public record BatchSkuLookupRequest(List<String> skus) {
}
