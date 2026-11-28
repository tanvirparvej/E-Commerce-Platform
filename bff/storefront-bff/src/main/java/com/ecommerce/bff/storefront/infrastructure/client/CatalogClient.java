package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.CategoryNodeDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductCardDto;
import com.ecommerce.bff.storefront.infrastructure.client.dto.ProductDetailDto;
import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.api.PageResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * Downstream RestClient adapter for catalog-service.
 */
@Component
public class CatalogClient {

    private static final String SERVICE_NAME = "catalog-service";
    private static final ParameterizedTypeReference<ApiResponse<List<CategoryNodeDto>>> CATEGORY_TREE_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<PageResponse<ProductCardDto>>> PRODUCTS_PAGE_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<ProductDetailDto>> PRODUCT_DETAIL_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient catalogRestClient;

    public CatalogClient(RestClient catalogRestClient) {
        this.catalogRestClient = catalogRestClient;
    }

    public List<CategoryNodeDto> getCategoryTree() {
        return DownstreamClientSupport.executeRequired(
                SERVICE_NAME,
                "CATEGORY_TREE_NOT_FOUND",
                "Catalog categories could not be found",
                () -> catalogRestClient.get()
                        .uri("/api/v1/catalog/categories/tree")
                        .retrieve()
                        .body(CATEGORY_TREE_TYPE)
        );
    }

    public PageResponse<ProductCardDto> getFeaturedProducts(int page, int size) {
        return DownstreamClientSupport.executeRequired(
                SERVICE_NAME,
                "PRODUCTS_NOT_FOUND",
                "Catalog products could not be found",
                () -> catalogRestClient.get()
                        .uri(uriBuilder -> uriBuilder
                                .path("/api/v1/catalog/products")
                                .queryParam("page", page)
                                .queryParam("size", size)
                                .build())
                        .retrieve()
                        .body(PRODUCTS_PAGE_TYPE)
        );
    }

    public ProductDetailDto getProductBySlug(String slug) {
        return DownstreamClientSupport.executeRequired(
                SERVICE_NAME,
                "PRODUCT_NOT_FOUND",
                "Product not found for slug: " + slug,
                () -> catalogRestClient.get()
                        .uri("/api/v1/catalog/products/{slug}", slug)
                        .retrieve()
                        .body(PRODUCT_DETAIL_TYPE)
        );
    }
}
