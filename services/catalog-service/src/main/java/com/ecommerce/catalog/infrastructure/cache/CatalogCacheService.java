package com.ecommerce.catalog.infrastructure.cache;

import com.ecommerce.catalog.api.dto.CategoryNodeResponse;
import com.ecommerce.catalog.api.dto.ProductDetailResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Redis cache-aside adapter for catalog product details and the category tree.
 */
@Service
public class CatalogCacheService {

    private static final Logger log = LoggerFactory.getLogger(CatalogCacheService.class);
    public static final String PRODUCT_KEY_PREFIX = "catalog:product:";
    public static final String CATEGORY_TREE_KEY = "catalog:categories:tree";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration productTtl;
    private final Duration categoryTreeTtl;

    public CatalogCacheService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${catalog.cache.product-ttl-minutes:30}") long productTtlMinutes,
            @Value("${catalog.cache.category-tree-ttl-minutes:120}") long categoryTreeTtlMinutes
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.productTtl = Duration.ofMinutes(productTtlMinutes);
        this.categoryTreeTtl = Duration.ofMinutes(categoryTreeTtlMinutes);
    }

    public Optional<ProductDetailResponse> getProduct(String slug) {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        String key = productKey(slug);
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json == null || json.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, ProductDetailResponse.class));
        } catch (Exception ex) {
            log.warn("Failed to read product cache for key={}: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    public void putProduct(String slug, ProductDetailResponse detail) {
        if (slug == null || slug.isBlank() || detail == null) {
            return;
        }
        String key = productKey(slug);
        try {
            String json = objectMapper.writeValueAsString(detail);
            redisTemplate.opsForValue().set(key, json, productTtl);
        } catch (Exception ex) {
            log.warn("Failed to write product cache for key={}: {}", key, ex.getMessage());
        }
    }

    public void evictProduct(String slug) {
        if (slug == null || slug.isBlank()) {
            return;
        }
        String key = productKey(slug);
        try {
            redisTemplate.delete(key);
        } catch (Exception ex) {
            log.warn("Failed to evict product cache for key={}: {}", key, ex.getMessage());
        }
    }

    public Optional<List<CategoryNodeResponse>> getCategoryTree() {
        try {
            String json = redisTemplate.opsForValue().get(CATEGORY_TREE_KEY);
            if (json == null || json.isBlank()) {
                return Optional.empty();
            }
            List<CategoryNodeResponse> tree = objectMapper.readValue(
                    json,
                    new TypeReference<List<CategoryNodeResponse>>() {
                    }
            );
            return Optional.of(tree);
        } catch (Exception ex) {
            log.warn("Failed to read category tree cache: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public void putCategoryTree(List<CategoryNodeResponse> tree) {
        if (tree == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(tree);
            redisTemplate.opsForValue().set(CATEGORY_TREE_KEY, json, categoryTreeTtl);
        } catch (Exception ex) {
            log.warn("Failed to write category tree cache: {}", ex.getMessage());
        }
    }

    public void evictCategoryTree() {
        try {
            redisTemplate.delete(CATEGORY_TREE_KEY);
        } catch (Exception ex) {
            log.warn("Failed to evict category tree cache: {}", ex.getMessage());
        }
    }

    public static String productKey(String slug) {
        return PRODUCT_KEY_PREFIX + slug;
    }
}
