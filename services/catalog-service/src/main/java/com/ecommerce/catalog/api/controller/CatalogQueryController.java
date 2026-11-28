package com.ecommerce.catalog.api.controller;

import com.ecommerce.catalog.api.dto.BatchSkuLookupRequest;
import com.ecommerce.catalog.api.dto.CategoryNodeResponse;
import com.ecommerce.catalog.api.dto.ProductCardResponse;
import com.ecommerce.catalog.api.dto.ProductDetailResponse;
import com.ecommerce.catalog.api.dto.SkuSnapshotResponse;
import com.ecommerce.catalog.application.query.BatchLookupSkusQuery;
import com.ecommerce.catalog.application.query.BatchLookupSkusQueryHandler;
import com.ecommerce.catalog.application.query.GetCategoryTreeQuery;
import com.ecommerce.catalog.application.query.GetCategoryTreeQueryHandler;
import com.ecommerce.catalog.application.query.GetProductBySlugQuery;
import com.ecommerce.catalog.application.query.GetProductBySlugQueryHandler;
import com.ecommerce.catalog.application.query.SearchProductsQuery;
import com.ecommerce.catalog.application.query.SearchProductsQueryHandler;
import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public CQRS Query controller for catalog search, product detail, category tree, and batch SKU lookup.
 */
@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Catalog Queries", description = "Read-side endpoints for storefront search, product details, categories, and SKU snapshots")
public class CatalogQueryController {

    private final SearchProductsQueryHandler searchProductsQueryHandler;
    private final GetProductBySlugQueryHandler getProductBySlugQueryHandler;
    private final GetCategoryTreeQueryHandler getCategoryTreeQueryHandler;
    private final BatchLookupSkusQueryHandler batchLookupSkusQueryHandler;

    public CatalogQueryController(
            SearchProductsQueryHandler searchProductsQueryHandler,
            GetProductBySlugQueryHandler getProductBySlugQueryHandler,
            GetCategoryTreeQueryHandler getCategoryTreeQueryHandler,
            BatchLookupSkusQueryHandler batchLookupSkusQueryHandler
    ) {
        this.searchProductsQueryHandler = searchProductsQueryHandler;
        this.getProductBySlugQueryHandler = getProductBySlugQueryHandler;
        this.getCategoryTreeQueryHandler = getCategoryTreeQueryHandler;
        this.batchLookupSkusQueryHandler = batchLookupSkusQueryHandler;
    }

    @GetMapping("/products")
    @Operation(summary = "Search products", description = "Full-text and filtered product search backed by the denormalized product_read_view projection")
    public ResponseEntity<ApiResponse<PageResponse<ProductCardResponse>>> searchProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Long minPrice,
            @RequestParam(required = false) Long maxPrice,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<ProductCardResponse> result = searchProductsQueryHandler.handle(
                new SearchProductsQuery(q, category, brand, minPrice, maxPrice, sort, page, size)
        );
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/products/{slug}")
    @Operation(summary = "Get product by slug", description = "Returns full product details using Redis cache-aside over product_read_view")
    public ResponseEntity<ApiResponse<ProductDetailResponse>> getProductBySlug(@PathVariable String slug) {
        ProductDetailResponse result = getProductBySlugQueryHandler.handle(new GetProductBySlugQuery(slug));
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/categories/tree")
    @Operation(summary = "Get category tree", description = "Returns the hierarchical active category tree using Redis cache-aside")
    public ResponseEntity<ApiResponse<List<CategoryNodeResponse>>> getCategoryTree() {
        List<CategoryNodeResponse> tree = getCategoryTreeQueryHandler.handle(new GetCategoryTreeQuery());
        return ResponseEntity.ok(ApiResponse.ok(tree));
    }

    @PostMapping("/skus/batch")
    @Operation(summary = "Batch lookup SKUs", description = "Returns authoritative SKU price and metadata snapshots for cart-service and order-service")
    public ResponseEntity<ApiResponse<List<SkuSnapshotResponse>>> batchLookupSkus(
            @Valid @RequestBody BatchSkuLookupRequest request
    ) {
        List<SkuSnapshotResponse> snapshots = batchLookupSkusQueryHandler.handle(
                new BatchLookupSkusQuery(request.skus())
        );
        return ResponseEntity.ok(ApiResponse.ok(snapshots));
    }
}
