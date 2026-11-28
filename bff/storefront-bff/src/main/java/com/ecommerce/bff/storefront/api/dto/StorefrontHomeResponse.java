package com.ecommerce.bff.storefront.api.dto;

import com.ecommerce.bff.storefront.infrastructure.client.dto.CategoryNodeDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductCardDto;

import java.util.List;

public record StorefrontHomeResponse(
        List<CategoryNodeDto> categories,
        List<ProductCardDto> featuredProducts,
        int cartItemCount,
        int cartTotalQuantity,
        boolean cartAvailable
) {
}
