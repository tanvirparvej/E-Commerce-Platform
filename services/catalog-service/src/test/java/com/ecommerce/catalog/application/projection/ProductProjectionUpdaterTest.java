package com.ecommerce.catalog.application.projection;

import com.ecommerce.catalog.domain.model.Brand;
import com.ecommerce.catalog.domain.model.Category;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductImage;
import com.ecommerce.catalog.domain.model.ProductReadView;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.model.SkuReadView;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.BrandWriteRepository;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductReadRepository;
import com.ecommerce.catalog.domain.repository.SkuReadRepository;
import com.ecommerce.catalog.infrastructure.cache.CatalogCacheService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductProjectionUpdaterTest {

    @Mock
    private ProductReadRepository productReadRepository;
    @Mock
    private SkuReadRepository skuReadRepository;
    @Mock
    private CategoryWriteRepository categoryWriteRepository;
    @Mock
    private BrandWriteRepository brandWriteRepository;
    @Mock
    private CatalogCacheService cacheService;

    private ProductProjectionUpdater updater;

    @BeforeEach
    void setUp() {
        updater = new ProductProjectionUpdater(
                productReadRepository,
                skuReadRepository,
                categoryWriteRepository,
                brandWriteRepository,
                cacheService,
                new ObjectMapper()
        );
    }

    @Test
    void syncProductUpsertsProjectionSyncsSkusAndEvictsOldAndNewSlugs() {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        Category category = new Category(categoryId, "Shoes", "shoes", "/apparel/shoes", null, null, 1);
        Brand brand = new Brand(brandId, "AcmeRun", "acmerun", null, null);
        Product product = new Product(productId, "Runner Pro", "runner-pro", "Lightweight shoe", categoryId, brandId, ProductStatus.ACTIVE);
        product.addVariant("RUN-10", "Size 10", 9900L, "USD", "{\"size\":\"10\"}", VariantStatus.ACTIVE);
        product.addVariant("RUN-11", "Size 11", 11900L, "USD", "{\"size\":\"11\"}", VariantStatus.ACTIVE);
        product.addVariant("RUN-OLD", "Discontinued", 5000L, "USD", "{}", VariantStatus.INACTIVE);
        product.replaceImages(List.of(
                new ProductImage(UUID.randomUUID(), "https://cdn.example.com/side.jpg", "Side", 1, false),
                new ProductImage(UUID.randomUUID(), "https://cdn.example.com/main.jpg", "Main", 0, true)
        ));

        SkuReadView existingRun10 = new SkuReadView("RUN-10", UUID.randomUUID(), productId, "Runner Pro", "runner-pro", 9900L, "USD", null, false, true);
        SkuReadView obsoleteSku = new SkuReadView("RUN-LEGACY", UUID.randomUUID(), productId, "Runner Pro", "runner-pro", 8900L, "USD", null, true, true);

        ProductReadView existingReadView = mock(ProductReadView.class);
        when(existingReadView.isInStock()).thenReturn(true);

        when(categoryWriteRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(brandWriteRepository.findById(brandId)).thenReturn(Optional.of(brand));
        when(skuReadRepository.findByProductId(productId)).thenReturn(List.of(existingRun10, obsoleteSku));
        when(productReadRepository.findById(productId)).thenReturn(Optional.of(existingReadView));

        updater.syncProduct(product, "runner-old");

        verify(productReadRepository).upsertProjection(
                eq(productId),
                eq("runner-pro"),
                eq("Runner Pro"),
                eq("Lightweight shoe"),
                eq(categoryId),
                eq("/apparel/shoes"),
                eq(brandId),
                eq("AcmeRun"),
                eq(9900L),
                eq(11900L),
                eq("USD"),
                eq("https://cdn.example.com/main.jpg"),
                eq(true),
                eq("ACTIVE"),
                anyString(),
                anyString(),
                anyString()
        );

        verify(skuReadRepository).deleteAll(List.of(obsoleteSku));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SkuReadView>> savedSkusCaptor = ArgumentCaptor.forClass(List.class);
        verify(skuReadRepository).saveAll(savedSkusCaptor.capture());
        List<SkuReadView> savedSkus = savedSkusCaptor.getValue();
        assertThat(savedSkus).hasSize(3);
        assertThat(savedSkus).filteredOn(s -> s.getSku().equals("RUN-10"))
                .singleElement()
                .satisfies(s -> {
                    assertThat(s.isInStock()).isFalse();
                    assertThat(s.isActive()).isTrue();
                });
        assertThat(savedSkus).filteredOn(s -> s.getSku().equals("RUN-OLD"))
                .singleElement()
                .satisfies(s -> assertThat(s.isActive()).isFalse());

        verify(cacheService).evictProduct("runner-pro");
        verify(cacheService).evictProduct("runner-old");
    }

    @Test
    void deleteProductRemovesReadViewsAndEvictsCache() {
        UUID productId = UUID.randomUUID();

        updater.deleteProduct(productId, "runner-pro");

        verify(skuReadRepository).deleteByProductId(productId);
        verify(productReadRepository).deleteById(productId);
        verify(cacheService).evictProduct("runner-pro");
    }

    @Test
    void updateStockStatusRecalculatesProductStockFlagAndEvictsCache() {
        UUID productId = UUID.randomUUID();
        SkuReadView sku1 = new SkuReadView("SKU-1", UUID.randomUUID(), productId, "Widget", "widget", 1000L, "USD", null, true, true);
        SkuReadView sku2 = new SkuReadView("SKU-2", UUID.randomUUID(), productId, "Widget", "widget", 1200L, "USD", null, false, true);

        when(skuReadRepository.findById("SKU-1")).thenReturn(Optional.of(sku1));
        when(skuReadRepository.findByProductId(productId)).thenReturn(List.of(sku1, sku2));

        updater.updateStockStatus("SKU-1", false);

        assertThat(sku1.isInStock()).isFalse();
        verify(skuReadRepository).save(sku1);
        verify(productReadRepository).updateInStock(productId, false);
        verify(cacheService).evictProduct("widget");
    }

    @Test
    void updateStockStatusKeepsProductInStockWhenAnotherActiveSkuHasStock() {
        UUID productId = UUID.randomUUID();
        SkuReadView sku1 = new SkuReadView("SKU-1", UUID.randomUUID(), productId, "Widget", "widget", 1000L, "USD", null, true, true);
        SkuReadView sku2 = new SkuReadView("SKU-2", UUID.randomUUID(), productId, "Widget", "widget", 1200L, "USD", null, true, true);

        when(skuReadRepository.findById("SKU-1")).thenReturn(Optional.of(sku1));
        when(skuReadRepository.findByProductId(productId)).thenReturn(List.of(sku1, sku2));

        updater.updateStockStatus("SKU-1", false);

        verify(productReadRepository).updateInStock(productId, true);
        verify(cacheService).evictProduct("widget");
    }

    @Test
    void updateStockStatusIgnoresUnknownSku() {
        when(skuReadRepository.findById("MISSING")).thenReturn(Optional.empty());

        updater.updateStockStatus("MISSING", true);

        verify(skuReadRepository, never()).save(any());
        verify(productReadRepository, never()).updateInStock(any(), anyBoolean());
        verify(cacheService, never()).evictProduct(anyString());
    }
}
