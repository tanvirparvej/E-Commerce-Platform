package com.ecommerce.catalog.infrastructure.cache;

import com.ecommerce.catalog.api.dto.CategoryNodeResponse;
import com.ecommerce.catalog.api.dto.ProductDetailResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private ObjectMapper objectMapper;
    private CatalogCacheService cacheService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        cacheService = new CatalogCacheService(redisTemplate, objectMapper, 30L, 120L);
    }

    @Test
    void productCachePutGetHitMissAndEvict() throws Exception {
        ProductDetailResponse detail = new ProductDetailResponse(
                UUID.randomUUID(), "desk-lamp", "Desk Lamp", "LED", "/home/lighting", "Lumen",
                4500L, 4500L, "USD", "https://cdn.example.com/lamp.jpg", true, Map.of(), List.of(), List.of()
        );
        String json = objectMapper.writeValueAsString(detail);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("catalog:product:desk-lamp")).thenReturn(json, (String) null, "{corrupt");

        assertThat(cacheService.getProduct("desk-lamp")).contains(detail);
        assertThat(cacheService.getProduct("desk-lamp")).isEmpty();
        assertThat(cacheService.getProduct("desk-lamp")).isEmpty();
        assertThat(cacheService.getProduct(" ")).isEmpty();

        cacheService.putProduct("desk-lamp", detail);
        verify(valueOperations).set(eq("catalog:product:desk-lamp"), anyString(), eq(Duration.ofMinutes(30)));

        cacheService.evictProduct("desk-lamp");
        verify(redisTemplate).delete("catalog:product:desk-lamp");

        cacheService.evictProduct(" ");
        verify(redisTemplate, never()).delete("catalog:product: ");
    }

    @Test
    void categoryTreeCachePutGetAndEvict() throws Exception {
        List<CategoryNodeResponse> tree = List.of(
                new CategoryNodeResponse(UUID.randomUUID(), "Home", "home", "/home", 1, List.of())
        );
        String json = objectMapper.writeValueAsString(tree);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CatalogCacheService.CATEGORY_TREE_KEY)).thenReturn(json, (String) null);

        assertThat(cacheService.getCategoryTree()).contains(tree);
        assertThat(cacheService.getCategoryTree()).isEmpty();

        cacheService.putCategoryTree(tree);
        verify(valueOperations).set(eq(CatalogCacheService.CATEGORY_TREE_KEY), anyString(), eq(Duration.ofMinutes(120)));

        cacheService.evictCategoryTree();
        verify(redisTemplate).delete(CatalogCacheService.CATEGORY_TREE_KEY);
    }
}
