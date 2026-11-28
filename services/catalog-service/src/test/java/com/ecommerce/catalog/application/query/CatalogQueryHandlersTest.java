package com.ecommerce.catalog.application.query;

import com.ecommerce.catalog.api.dto.CategoryNodeResponse;
import com.ecommerce.catalog.api.dto.ProductCardResponse;
import com.ecommerce.catalog.api.dto.ProductDetailResponse;
import com.ecommerce.catalog.api.dto.SkuSnapshotResponse;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.model.ProductReadView;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.model.SkuReadView;
import com.ecommerce.catalog.domain.repository.CategoryReadRepository;
import com.ecommerce.catalog.domain.repository.ProductReadRepository;
import com.ecommerce.catalog.domain.repository.SkuReadRepository;
import com.ecommerce.catalog.infrastructure.cache.CatalogCacheService;
import com.ecommerce.common.api.PageResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogQueryHandlersTest {

    @Mock
    private ProductReadRepository productReadRepository;
    @Mock
    private CategoryReadRepository categoryReadRepository;
    @Mock
    private SkuReadRepository skuReadRepository;
    @Mock
    private CatalogCacheService cacheService;

    private GetProductBySlugQueryHandler getProductBySlugHandler;
    private GetCategoryTreeQueryHandler getCategoryTreeHandler;
    private SearchProductsQueryHandler searchProductsHandler;
    private BatchLookupSkusQueryHandler batchLookupSkusHandler;

    @BeforeEach
    void setUp() {
        getProductBySlugHandler = new GetProductBySlugQueryHandler(productReadRepository, cacheService, new ObjectMapper());
        getCategoryTreeHandler = new GetCategoryTreeQueryHandler(categoryReadRepository, cacheService);
        searchProductsHandler = new SearchProductsQueryHandler(productReadRepository);
        batchLookupSkusHandler = new BatchLookupSkusQueryHandler(skuReadRepository);
    }

    @Test
    void getProductBySlugReturnsCachedValueOnCacheHit() {
        ProductDetailResponse cached = new ProductDetailResponse(
                UUID.randomUUID(), "keyboard", "Keyboard", "Desc", "/electronics", "KeyCo",
                9900L, 12900L, "USD", null, true, Map.of(), List.of(), List.of()
        );
        when(cacheService.getProduct("keyboard")).thenReturn(Optional.of(cached));

        ProductDetailResponse result = getProductBySlugHandler.handle(new GetProductBySlugQuery(" Keyboard "));

        assertThat(result).isSameAs(cached);
        verifyNoInteractions(productReadRepository);
    }

    @Test
    void getProductBySlugQueriesReadViewAndPopulatesCacheOnMiss() {
        UUID productId = UUID.randomUUID();
        ProductReadView view = mock(ProductReadView.class);
        when(view.getProductId()).thenReturn(productId);
        when(view.getSlug()).thenReturn("keyboard");
        when(view.getName()).thenReturn("Keyboard");
        when(view.getDescription()).thenReturn("Mechanical");
        when(view.getCategoryPath()).thenReturn("/electronics");
        when(view.getBrandName()).thenReturn("KeyCo");
        when(view.getMinPriceCents()).thenReturn(9900L);
        when(view.getMaxPriceCents()).thenReturn(12900L);
        when(view.getCurrency()).thenReturn("USD");
        when(view.getPrimaryImage()).thenReturn("https://cdn.example.com/kb.jpg");
        when(view.isInStock()).thenReturn(true);
        when(view.getAttributesJson()).thenReturn("{\"layout\":\"75%\"}");
        when(view.getVariantsJson()).thenReturn("[]");
        when(view.getImagesJson()).thenReturn("[]");

        when(cacheService.getProduct("keyboard")).thenReturn(Optional.empty());
        when(productReadRepository.findBySlugAndStatus("keyboard", ProductStatus.ACTIVE.name()))
                .thenReturn(Optional.of(view));

        ProductDetailResponse result = getProductBySlugHandler.handle(new GetProductBySlugQuery("keyboard"));

        assertThat(result.productId()).isEqualTo(productId);
        assertThat(result.attributes()).containsEntry("layout", "75%");
        verify(cacheService).putProduct("keyboard", result);
    }

    @Test
    void getProductBySlugThrowsWhenNotFound() {
        when(cacheService.getProduct("missing")).thenReturn(Optional.empty());
        when(productReadRepository.findBySlugAndStatus("missing", ProductStatus.ACTIVE.name()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> getProductBySlugHandler.handle(new GetProductBySlugQuery("missing")))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void getCategoryTreeUsesCacheAndBuildsHierarchyOnMiss() {
        List<CategoryNodeResponse> cachedTree = List.of(
                new CategoryNodeResponse(UUID.randomUUID(), "Cached", "cached", "/cached", 1, List.of())
        );
        when(cacheService.getCategoryTree()).thenReturn(Optional.of(cachedTree));
        assertThat(getCategoryTreeHandler.handle(new GetCategoryTreeQuery())).isSameAs(cachedTree);
        verifyNoInteractions(categoryReadRepository);

        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Category root = new Category(rootId, "Electronics", "electronics", "/electronics", null, null, 1);
        Category child = new Category(childId, "Laptops", "laptops", "/electronics/laptops", rootId, null, 2);

        when(cacheService.getCategoryTree()).thenReturn(Optional.empty());
        when(categoryReadRepository.findByActiveTrueOrderBySortOrderAscNameAsc()).thenReturn(List.of(root, child));

        List<CategoryNodeResponse> built = getCategoryTreeHandler.handle(new GetCategoryTreeQuery());

        assertThat(built).hasSize(1);
        assertThat(built.get(0).slug()).isEqualTo("electronics");
        assertThat(built.get(0).children()).hasSize(1);
        assertThat(built.get(0).children().get(0).slug()).isEqualTo("laptops");
        verify(cacheService).putCategoryTree(built);
    }

    @Test
    void searchProductsClampsPaginationAndMapsCards() {
        UUID productId = UUID.randomUUID();
        ProductReadView view = mock(ProductReadView.class);
        when(view.getProductId()).thenReturn(productId);
        when(view.getSlug()).thenReturn("mouse");
        when(view.getName()).thenReturn("Gaming Mouse");
        when(view.getCategoryPath()).thenReturn("/electronics/mice");
        when(view.getBrandName()).thenReturn("Logi");
        when(view.getMinPriceCents()).thenReturn(4900L);
        when(view.getMaxPriceCents()).thenReturn(5900L);
        when(view.getCurrency()).thenReturn("USD");
        when(view.getPrimaryImage()).thenReturn("https://cdn.example.com/mouse.jpg");
        when(view.isInStock()).thenReturn(true);

        when(productReadRepository.searchProducts(
                eq("mouse"), eq("electronics"), eq("Logi"), eq(1000L), eq(10000L), eq("price_asc"),
                eq(PageRequest.of(0, 100))
        )).thenReturn(new PageImpl<>(List.of(view), PageRequest.of(0, 100), 1));

        PageResponse<ProductCardResponse> page = searchProductsHandler.handle(
                new SearchProductsQuery("mouse", "electronics", "Logi", 1000L, 10000L, "price_asc", -2, 500)
        );

        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(100);
        assertThat(page.totalElements()).isEqualTo(1);
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).slug()).isEqualTo("mouse");
    }

    @Test
    void batchLookupSkusDeduplicatesAndHandlesEmptyInputs() {
        assertThat(batchLookupSkusHandler.handle(new BatchLookupSkusQuery(List.of()))).isEmpty();
        assertThat(batchLookupSkusHandler.handle(new BatchLookupSkusQuery(List.of("  ")))).isEmpty();
        verify(skuReadRepository, never()).findBySkuIn(any());

        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        SkuReadView view = new SkuReadView("SKU-1", variantId, productId, "Widget", "widget", 3500L, "USD", "img", true, true);
        when(skuReadRepository.findBySkuIn(List.of("SKU-1", "SKU-2"))).thenReturn(List.of(view));

        List<SkuSnapshotResponse> snapshots = batchLookupSkusHandler.handle(
                new BatchLookupSkusQuery(List.of(" SKU-1 ", "SKU-1", "SKU-2"))
        );

        assertThat(snapshots).hasSize(1);
        assertThat(snapshots.get(0).sku()).isEqualTo("SKU-1");
        assertThat(snapshots.get(0).priceCents()).isEqualTo(3500L);
        assertThat(snapshots.get(0).active()).isTrue();
    }
}
