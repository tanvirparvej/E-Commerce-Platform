package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CreateVariantRequest;
import com.ecommerce.catalog.api.dto.ProductImageRequest;
import com.ecommerce.catalog.api.dto.ProductWriteResponse;
import com.ecommerce.catalog.api.dto.VariantWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.BrandNotFoundException;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.exception.DuplicateSkuException;
import com.ecommerce.catalog.domain.exception.DuplicateSlugException;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.exception.VariantNotFoundException;
import com.ecommerce.catalog.domain.model.OutboxEvent;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.model.ProductVariant;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.BrandWriteRepository;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.OutboxEventWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductVariantWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductAndVariantCommandHandlersTest {

    @Mock
    private ProductWriteRepository productRepository;
    @Mock
    private ProductVariantWriteRepository variantRepository;
    @Mock
    private CategoryWriteRepository categoryRepository;
    @Mock
    private BrandWriteRepository brandRepository;
    @Mock
    private ProductProjectionUpdater projectionUpdater;
    @Mock
    private OutboxEventWriteRepository outboxRepository;

    private CreateProductCommandHandler createProductHandler;
    private UpdateProductCommandHandler updateProductHandler;
    private DeleteProductCommandHandler deleteProductHandler;
    private AddVariantCommandHandler addVariantHandler;
    private UpdateVariantCommandHandler updateVariantHandler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        CatalogCommandSupport support = new CatalogCommandSupport(outboxRepository, objectMapper);
        createProductHandler = new CreateProductCommandHandler(
                productRepository, variantRepository, categoryRepository, brandRepository, projectionUpdater, support
        );
        updateProductHandler = new UpdateProductCommandHandler(
                productRepository, categoryRepository, brandRepository, projectionUpdater, support
        );
        deleteProductHandler = new DeleteProductCommandHandler(productRepository, projectionUpdater, support);
        addVariantHandler = new AddVariantCommandHandler(productRepository, variantRepository, projectionUpdater, support);
        updateVariantHandler = new UpdateVariantCommandHandler(productRepository, projectionUpdater, support);
    }

    @Test
    void createProductPersistsAggregateSyncsProjectionAndEnqueuesOutboxEvent() {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();

        when(productRepository.existsBySlug("mechanical-keyboard")).thenReturn(false);
        when(categoryRepository.existsById(categoryId)).thenReturn(true);
        when(brandRepository.existsById(brandId)).thenReturn(true);
        when(variantRepository.existsBySku("KB-RED-01")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateProductCommand command = new CreateProductCommand(
                " Mechanical Keyboard ",
                "Mechanical-Keyboard",
                "Hot-swappable 75%",
                categoryId,
                brandId,
                "ACTIVE",
                List.of(new CreateVariantRequest("KB-RED-01", "Red Switch", 12900L, "USD", Map.of("switch", "red"), "ACTIVE")),
                List.of(new ProductImageRequest("https://cdn.example.com/kb.jpg", "Keyboard", 0, true))
        );

        ProductWriteResponse response = createProductHandler.handle(command);

        assertThat(response.slug()).isEqualTo("mechanical-keyboard");
        assertThat(response.variants()).hasSize(1);
        assertThat(response.variants().get(0).sku()).isEqualTo("KB-RED-01");

        verify(projectionUpdater).syncProduct(any(Product.class));
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(CatalogTopicConstants.PRODUCT_CREATED);
        assertThat(outboxCaptor.getValue().getAggregateType()).isEqualTo("Product");
    }

    @Test
    void createProductValidatesSlugCategoryBrandAndUniqueSkus() {
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        CreateVariantRequest v1 = new CreateVariantRequest("SKU-1", "One", 1000L, "USD", Map.of(), null);

        when(productRepository.existsBySlug("dup")).thenReturn(true);
        assertThatThrownBy(() -> createProductHandler.handle(
                new CreateProductCommand("P", "dup", null, categoryId, null, null, List.of(v1), null)))
                .isInstanceOf(DuplicateSlugException.class);

        when(productRepository.existsBySlug("ok")).thenReturn(false);
        when(categoryRepository.existsById(categoryId)).thenReturn(false);
        assertThatThrownBy(() -> createProductHandler.handle(
                new CreateProductCommand("P", "ok", null, categoryId, null, null, List.of(v1), null)))
                .isInstanceOf(CategoryNotFoundException.class);

        when(categoryRepository.existsById(categoryId)).thenReturn(true);
        when(brandRepository.existsById(brandId)).thenReturn(false);
        assertThatThrownBy(() -> createProductHandler.handle(
                new CreateProductCommand("P", "ok", null, categoryId, brandId, null, List.of(v1), null)))
                .isInstanceOf(BrandNotFoundException.class);

        when(brandRepository.existsById(brandId)).thenReturn(true);
        assertThatThrownBy(() -> createProductHandler.handle(
                new CreateProductCommand("P", "ok", null, categoryId, brandId, null, List.of(v1, v1), null)))
                .isInstanceOf(DuplicateSkuException.class);
    }

    @Test
    void updateProductSyncsProjectionWithPreviousSlugAndEmitsUpdatedEvent() {
        UUID productId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Product existing = new Product(productId, "Old Name", "old-slug", "desc", categoryId, null, ProductStatus.ACTIVE);

        when(productRepository.findDetailedById(productId)).thenReturn(Optional.of(existing));
        when(productRepository.existsBySlugAndIdNot("new-slug", productId)).thenReturn(false);
        when(categoryRepository.existsById(categoryId)).thenReturn(true);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductWriteResponse response = updateProductHandler.handle(new UpdateProductCommand(
                productId, "New Name", "new-slug", "new desc", categoryId, null, "ACTIVE", List.of()
        ));

        assertThat(response.slug()).isEqualTo("new-slug");
        verify(projectionUpdater).syncProduct(existing, "old-slug");
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(CatalogTopicConstants.PRODUCT_UPDATED);
    }

    @Test
    void deleteProductArchivesDeletesProjectionAndEmitsUpdatedEvent() {
        UUID productId = UUID.randomUUID();
        Product existing = new Product(productId, "Lamp", "desk-lamp", null, UUID.randomUUID(), null, ProductStatus.ACTIVE);

        when(productRepository.findDetailedById(productId)).thenReturn(Optional.of(existing));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        deleteProductHandler.handle(new DeleteProductCommand(productId));

        assertThat(existing.getStatus()).isEqualTo(ProductStatus.ARCHIVED);
        verify(projectionUpdater).deleteProduct(productId, "desk-lamp");
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo(CatalogTopicConstants.PRODUCT_UPDATED);
    }

    @Test
    void addVariantRejectsDuplicateSkuAndSavesNewVariant() {
        UUID productId = UUID.randomUUID();
        Product product = new Product(productId, "Shirt", "shirt", null, UUID.randomUUID(), null, ProductStatus.ACTIVE);

        when(productRepository.findDetailedById(productId)).thenReturn(Optional.of(product));
        when(variantRepository.existsBySku("SHIRT-L")).thenReturn(true);

        assertThatThrownBy(() -> addVariantHandler.handle(
                new AddVariantCommand(productId, "SHIRT-L", "Large", 2500L, "USD", Map.of("size", "L"), "ACTIVE")))
                .isInstanceOf(DuplicateSkuException.class);

        when(variantRepository.existsBySku("SHIRT-M")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        VariantWriteResponse response = addVariantHandler.handle(
                new AddVariantCommand(productId, "SHIRT-M", "Medium", 2500L, "USD", Map.of("size", "M"), "ACTIVE")
        );

        assertThat(response.sku()).isEqualTo("SHIRT-M");
        assertThat(response.priceCents()).isEqualTo(2500L);
        verify(projectionUpdater).syncProduct(product);
    }

    @Test
    void updateVariantEmitsSkuPriceChangedOnlyWhenPriceChanges() {
        UUID productId = UUID.randomUUID();
        Product product = new Product(productId, "Shirt", "shirt", null, UUID.randomUUID(), null, ProductStatus.ACTIVE);
        ProductVariant variant = product.addVariant("SHIRT-S", "Small", 2000L, "USD", "{}", VariantStatus.ACTIVE);

        when(productRepository.findDetailedById(productId)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        // Same price -> only PRODUCT_UPDATED
        updateVariantHandler.handle(new UpdateVariantCommand(
                productId, variant.getId(), "Small v2", 2000L, "USD", Map.of("size", "S"), "ACTIVE"
        ));
        verify(outboxRepository, times(1)).save(any(OutboxEvent.class));

        // Price changed -> PRODUCT_UPDATED + SKU_PRICE_CHANGED
        updateVariantHandler.handle(new UpdateVariantCommand(
                productId, variant.getId(), "Small v2", 1800L, "USD", Map.of("size", "S"), "ACTIVE"
        ));
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository, times(3)).save(captor.capture());
        List<String> eventTypes = captor.getAllValues().stream().map(OutboxEvent::getEventType).toList();
        assertThat(eventTypes).containsExactly(
                CatalogTopicConstants.PRODUCT_UPDATED,
                CatalogTopicConstants.PRODUCT_UPDATED,
                CatalogTopicConstants.SKU_PRICE_CHANGED
        );

        // Missing variant or product
        assertThatThrownBy(() -> updateVariantHandler.handle(
                new UpdateVariantCommand(productId, UUID.randomUUID(), "X", 100L, "USD", Map.of(), "ACTIVE")))
                .isInstanceOf(VariantNotFoundException.class);

        UUID unknownProductId = UUID.randomUUID();
        when(productRepository.findDetailedById(unknownProductId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> updateVariantHandler.handle(
                new UpdateVariantCommand(unknownProductId, variant.getId(), "X", 100L, "USD", Map.of(), "ACTIVE")))
                .isInstanceOf(ProductNotFoundException.class);
    }
}
