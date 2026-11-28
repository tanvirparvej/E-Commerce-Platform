package com.ecommerce.catalog.domain.repository;

import com.ecommerce.catalog.domain.model.ProductReadView;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Custom native PostgreSQL search and projection upsert operations for product_read_view.
 */
public interface ProductReadRepositoryCustom {

    Page<ProductReadView> searchProducts(
            String query,
            String category,
            String brand,
            Long minPriceCents,
            Long maxPriceCents,
            String sort,
            Pageable pageable
    );

    void upsertProjection(
            UUID productId,
            String slug,
            String name,
            String description,
            UUID categoryId,
            String categoryPath,
            UUID brandId,
            String brandName,
            long minPriceCents,
            long maxPriceCents,
            String currency,
            String primaryImage,
            boolean inStock,
            String status,
            String attributesJson,
            String variantsJson,
            String imagesJson
    );
}
