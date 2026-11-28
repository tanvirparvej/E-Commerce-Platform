package com.ecommerce.catalog.application.query;

import com.ecommerce.catalog.api.dto.ImageSummaryResponse;
import com.ecommerce.catalog.api.dto.ProductDetailResponse;
import com.ecommerce.catalog.api.dto.VariantSummaryResponse;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.model.ProductReadView;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.repository.ProductReadRepository;
import com.ecommerce.catalog.infrastructure.cache.CatalogCacheService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class GetProductBySlugQueryHandler {

    private final ProductReadRepository productReadRepository;
    private final CatalogCacheService cacheService;
    private final ObjectMapper objectMapper;

    public GetProductBySlugQueryHandler(
            ProductReadRepository productReadRepository,
            CatalogCacheService cacheService,
            ObjectMapper objectMapper
    ) {
        this.productReadRepository = productReadRepository;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ProductDetailResponse handle(GetProductBySlugQuery query) {
        String slug = query.slug().trim().toLowerCase();

        Optional<ProductDetailResponse> cached = cacheService.getProduct(slug);
        if (cached.isPresent()) {
            return cached.get();
        }

        ProductReadView view = productReadRepository.findBySlugAndStatus(slug, ProductStatus.ACTIVE.name())
                .orElseThrow(() -> new ProductNotFoundException(slug));

        ProductDetailResponse response = toDetailResponse(view);
        cacheService.putProduct(slug, response);
        return response;
    }

    private ProductDetailResponse toDetailResponse(ProductReadView view) {
        return new ProductDetailResponse(
                view.getProductId(),
                view.getSlug(),
                view.getName(),
                view.getDescription(),
                view.getCategoryPath(),
                view.getBrandName(),
                view.getMinPriceCents(),
                view.getMaxPriceCents(),
                view.getCurrency(),
                view.getPrimaryImage(),
                view.isInStock(),
                readJson(view.getAttributesJson(), new TypeReference<Map<String, Object>>() {}, Map.of()),
                readJson(view.getVariantsJson(), new TypeReference<List<VariantSummaryResponse>>() {}, List.of()),
                readJson(view.getImagesJson(), new TypeReference<List<ImageSummaryResponse>>() {}, List.of())
        );
    }

    private <T> T readJson(String json, TypeReference<T> typeRef, T fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception ex) {
            return fallback;
        }
    }
}
