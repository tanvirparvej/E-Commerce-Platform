package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.CreateVariantRequest;
import com.ecommerce.catalog.api.dto.ProductWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.BrandNotFoundException;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.exception.DuplicateSkuException;
import com.ecommerce.catalog.domain.exception.DuplicateSlugException;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.BrandWriteRepository;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductVariantWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.ecommerce.catalog.infrastructure.messaging.event.ProductCreatedPayload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class CreateProductCommandHandler {

    private final ProductWriteRepository productRepository;
    private final ProductVariantWriteRepository variantRepository;
    private final CategoryWriteRepository categoryRepository;
    private final BrandWriteRepository brandRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public CreateProductCommandHandler(
            ProductWriteRepository productRepository,
            ProductVariantWriteRepository variantRepository,
            CategoryWriteRepository categoryRepository,
            BrandWriteRepository brandRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public ProductWriteResponse handle(CreateProductCommand command) {
        String slug = support.normalizeSlug(command.slug());
        if (productRepository.existsBySlug(slug)) {
            throw new DuplicateSlugException("Product", slug);
        }
        if (!categoryRepository.existsById(command.categoryId())) {
            throw new CategoryNotFoundException(command.categoryId());
        }
        if (command.brandId() != null && !brandRepository.existsById(command.brandId())) {
            throw new BrandNotFoundException(command.brandId());
        }

        ProductStatus status = support.parseProductStatus(command.status(), ProductStatus.ACTIVE);
        Product product = new Product(
                UUID.randomUUID(),
                command.name().trim(),
                slug,
                command.description(),
                command.categoryId(),
                command.brandId(),
                status
        );

        Set<String> seenSkus = new HashSet<>();
        for (CreateVariantRequest variantReq : command.variants()) {
            String sku = variantReq.sku().trim();
            if (!seenSkus.add(sku) || variantRepository.existsBySku(sku)) {
                throw new DuplicateSkuException(sku);
            }
            VariantStatus variantStatus = support.parseVariantStatus(variantReq.status(), VariantStatus.ACTIVE);
            product.addVariant(
                    sku,
                    variantReq.title(),
                    variantReq.priceCents(),
                    variantReq.currency(),
                    support.writeAttributesJson(variantReq.attributes()),
                    variantStatus
            );
        }

        product.replaceImages(support.toProductImages(command.images()));

        Product saved = productRepository.save(product);
        projectionUpdater.syncProduct(saved);

        support.enqueueOutboxEvent(
                "Product",
                saved.getId(),
                CatalogTopicConstants.PRODUCT_CREATED,
                new ProductCreatedPayload(
                        saved.getId(),
                        saved.getSlug(),
                        saved.getName(),
                        saved.getCategoryId(),
                        saved.getBrandId(),
                        saved.getStatus().name(),
                        support.toSkuSummaries(saved)
                )
        );

        return support.toProductResponse(saved);
    }
}
