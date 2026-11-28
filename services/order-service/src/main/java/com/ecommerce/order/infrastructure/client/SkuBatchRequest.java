package com.ecommerce.order.infrastructure.client;

import java.util.List;

/**
 * Request body sent to catalog-service batch SKU lookup endpoint.
 */
public record SkuBatchRequest(List<String> skus) {
}
