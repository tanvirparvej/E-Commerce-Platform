package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.ProductWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.BrandNotFoundException;
import com.ecommerce.catalog.domain.exception.CategoryNotFoundException;
import com.ecommerce.catalog.domain.exception.DuplicateSlugException;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductStatus;
import com.ecommerce.catalog.domain.repository.BrandWriteRepository;
import com.ecommerce.catalog.domain.repository.CategoryWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.ecommerce.catalog.infrastructure.messaging.event.ProductUpdatedPayload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateProductCommandHandler {

    private final ProductWriteRepository productRepository;
    private final CategoryWriteRepository categoryRepository;
    private final BrandWriteRepository brandRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public UpdateProductCommandHandler(
            ProductWriteRepository productRepository,
            CategoryWriteRepository categoryRepository,
            BrandWriteRepository brandRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public ProductWriteResponse handle(UpdateProductCommand command) {
        Product product = productRepository.findDetailedById(command.productId())
                .orElseThrow(() -> new ProductNotFoundException(command.productId()));

        String previousSlug = product.getSlug();
        String slug = support.normalizeSlug(command.slug());
        if (productRepository.existsBySlugAndIdNot(slug, product.getId())) {
            throw new DuplicateSlugException("Product", slug);
        }
        if (!categoryRepository.existsById(command.categoryId())) {
            throw new CategoryNotFoundException(command.categoryId());
        }
        if (command.brandId() != null && !brandRepository.existsById(command.brandId())) {
            throw new BrandNotFoundException(command.brandId());
        }

        ProductStatus status = support.parseProductStatus(command.status(), product.getStatus());
        product.update(command.name().trim(), slug, command.description(), command.categoryId(), command.brandId(), status);

        if (command.images() != null) {
            product.replaceImages(support.toProductImages(command.images()));
        }

        Product saved = productRepository.save(product);
        projectionUpdater.syncProduct(saved, previousSlug);

        support.enqueueOutboxEvent(
                "Product",
                saved.getId(),
                CatalogTopicConstants.PRODUCT_UPDATED,
                new ProductUpdatedPayload(
                        saved.getId(),
                        saved.getSlug(),
                        saved.getName(),
                        saved.getStatus().name(),
                        support.toSkuSummaries(saved)
                )
        );

        return support.toProductResponse(saved);
    }
}
