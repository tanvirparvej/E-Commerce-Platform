package com.ecommerce.catalog.application.projection;

import com.ecommerce.catalog.api.dto.ImageSummaryResponse;
import com.ecommerce.catalog.api.dto.VariantSummaryResponse;
import com.ecommerce.catalog.domain.model.Brand;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductImage;
import com.ecommerce.catalog.domain.model.ProductReadView;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.model.ProductVariant;
import com.ecommerce.catalog.domain.model.SkuReadView;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.BrandWriteRepository;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductReadRepository;
import com.ecommerce.catalog.domain.repository.SkuReadRepository;
import com.ecommerce.catalog.infrastructure.cache.CatalogCacheService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Synchronizes CQRS read projections (product_read_view, sku_read_view) and evicts Redis cache keys.
 */
@Service
public class ProductProjectionUpdater {

    private static final Logger log = LoggerFactory.getLogger(ProductProjectionUpdater.class);

    private final ProductReadRepository productReadRepository;
    private final SkuReadRepository skuReadRepository;
    private final CategoryWriteRepository categoryWriteRepository;
    private final BrandWriteRepository brandWriteRepository;
    private final CatalogCacheService cacheService;
    private final ObjectMapper objectMapper;

    public ProductProjectionUpdater(
            ProductReadRepository productReadRepository,
            SkuReadRepository skuReadRepository,
            CategoryWriteRepository categoryWriteRepository,
            BrandWriteRepository brandWriteRepository,
            CatalogCacheService cacheService,
            ObjectMapper objectMapper
    ) {
        this.productReadRepository = productReadRepository;
        this.skuReadRepository = skuReadRepository;
        this.categoryWriteRepository = categoryWriteRepository;
        this.brandWriteRepository = brandWriteRepository;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void syncProduct(Product product) {
        syncProduct(product, null);
    }

    @Transactional
    public void syncProduct(Product product, String previousSlug) {
        String categoryPath = categoryWriteRepository.findById(product.getCategoryId())
                .map(Category::getPath)
                .orElse("/uncategorized");
        String brandName = product.getBrandId() != null
                ? brandWriteRepository.findById(product.getBrandId()).map(Brand::getName).orElse(null)
                : null;

        List<ProductVariant> variants = product.getVariants();
        List<ProductVariant> priceCandidates = variants.stream()
                .filter(v -> v.getStatus() == VariantStatus.ACTIVE)
                .toList();
        if (priceCandidates.isEmpty()) {
            priceCandidates = variants;
        }

        long minPriceCents = priceCandidates.stream()
                .mapToLong(ProductVariant::getPriceCents)
                .min()
                .orElse(0L);
        long maxPriceCents = priceCandidates.stream()
                .mapToLong(ProductVariant::getPriceCents)
                .max()
                .orElse(0L);
        String currency = priceCandidates.stream()
                .map(ProductVariant::getCurrency)
                .findFirst()
                .orElse("USD");

        List<ImageSummaryResponse> imageSummaries = product.getImages().stream()
                .sorted(Comparator.comparingInt(ProductImage::getSortOrder))
                .map(img -> new ImageSummaryResponse(
                        img.getId(),
                        img.getUrl(),
                        img.getAltText(),
                        img.getSortOrder(),
                        img.isPrimary()
                ))
                .toList();

        String primaryImage = imageSummaries.stream()
                .filter(ImageSummaryResponse::primary)
                .map(ImageSummaryResponse::url)
                .findFirst()
                .orElseGet(() -> imageSummaries.stream()
                        .map(ImageSummaryResponse::url)
                        .findFirst()
                        .orElse(null));

        Map<String, Object> aggregatedAttributes = new LinkedHashMap<>();
        List<VariantSummaryResponse> variantSummaries = variants.stream()
                .map(v -> {
                    Map<String, Object> attrs = parseAttributes(v.getAttributesJson());
                    aggregatedAttributes.putAll(attrs);
                    return new VariantSummaryResponse(
                            v.getId(),
                            v.getSku(),
                            v.getTitle(),
                            v.getPriceCents(),
                            v.getCurrency(),
                            attrs,
                            v.getStatus().name()
                    );
                })
                .toList();

        Map<String, Boolean> existingSkuStock = skuReadRepository.findByProductId(product.getId()).stream()
                .collect(Collectors.toMap(SkuReadView::getSku, SkuReadView::isInStock, (a, b) -> a));

        boolean inStock = productReadRepository.findById(product.getId())
                .map(ProductReadView::isInStock)
                .orElse(true);

        productReadRepository.upsertProjection(
                product.getId(),
                product.getSlug(),
                product.getName(),
                product.getDescription(),
                product.getCategoryId(),
                categoryPath,
                product.getBrandId(),
                brandName,
                minPriceCents,
                maxPriceCents,
                currency,
                primaryImage,
                inStock,
                product.getStatus().name(),
                toJson(aggregatedAttributes, "{}"),
                toJson(variantSummaries, "[]"),
                toJson(imageSummaries, "[]")
        );

        syncSkuReadViews(product, primaryImage, existingSkuStock);

        cacheService.evictProduct(product.getSlug());
        if (previousSlug != null && !previousSlug.equals(product.getSlug())) {
            cacheService.evictProduct(previousSlug);
        }
    }

    @Transactional
    public void deleteProduct(UUID productId, String slug) {
        skuReadRepository.deleteByProductId(productId);
        productReadRepository.deleteById(productId);
        cacheService.evictProduct(slug);
    }

    @Transactional
    public void updateStockStatus(String sku, boolean inStock) {
        Optional<SkuReadView> skuViewOpt = skuReadRepository.findById(sku);
        if (skuViewOpt.isEmpty()) {
            log.debug("Ignoring stock update for unknown SKU={}", sku);
            return;
        }
        SkuReadView skuView = skuViewOpt.get();
        skuView.updateStock(inStock);
        skuReadRepository.save(skuView);

        List<SkuReadView> productSkus = skuReadRepository.findByProductId(skuView.getProductId());
        boolean productInStock = productSkus.stream()
                .anyMatch(s -> s.isActive() && s.isInStock());

        productReadRepository.updateInStock(skuView.getProductId(), productInStock);
        cacheService.evictProduct(skuView.getSlug());
    }

    public void evictCategoryTree() {
        cacheService.evictCategoryTree();
    }

    private void syncSkuReadViews(Product product, String primaryImage, Map<String, Boolean> existingSkuStock) {
        List<SkuReadView> existing = skuReadRepository.findByProductId(product.getId());
        Set<String> currentSkus = product.getVariants().stream()
                .map(ProductVariant::getSku)
                .collect(Collectors.toSet());

        List<SkuReadView> obsolete = existing.stream()
                .filter(s -> !currentSkus.contains(s.getSku()))
                .toList();
        if (!obsolete.isEmpty()) {
            skuReadRepository.deleteAll(obsolete);
        }

        boolean productActive = product.getStatus() == ProductStatus.ACTIVE;
        List<SkuReadView> updatedViews = product.getVariants().stream()
                .map(v -> {
                    boolean skuInStock = existingSkuStock.getOrDefault(v.getSku(), true);
                    boolean active = productActive && v.getStatus() == VariantStatus.ACTIVE;
                    return new SkuReadView(
                            v.getSku(),
                            v.getId(),
                            product.getId(),
                            product.getName(),
                            product.getSlug(),
                            v.getPriceCents(),
                            v.getCurrency(),
                            primaryImage,
                            skuInStock,
                            active
                    );
                })
                .toList();
        skuReadRepository.saveAll(updatedViews);
    }

    private Map<String, Object> parseAttributes(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private String toJson(Object value, String fallback) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return fallback;
        }
    }
}
