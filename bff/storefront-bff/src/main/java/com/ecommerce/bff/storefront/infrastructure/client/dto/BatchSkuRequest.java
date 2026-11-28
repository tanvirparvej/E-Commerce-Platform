package com.ecommerce.bff.storefront.infrastructure.client.dto;

import java.util.List;

public record BatchSkuRequest(List<String> skus) {
}
