package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.VariantWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.DuplicateSkuException;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductVariant;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.ProductVariantWriteRepository;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.ecommerce.catalog.infrastructure.messaging.event.ProductUpdatedPayload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AddVariantCommandHandler {

    private final ProductWriteRepository productRepository;
    private final ProductVariantWriteRepository variantRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public AddVariantCommandHandler(
            ProductWriteRepository productRepository,
            ProductVariantWriteRepository variantRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public VariantWriteResponse handle(AddVariantCommand command) {
        Product product = productRepository.findDetailedById(command.productId())
                .orElseThrow(() -> new ProductNotFoundException(command.productId()));

        String sku = command.sku().trim();
        if (variantRepository.existsBySku(sku)) {
            throw new DuplicateSkuException(sku);
        }

        VariantStatus status = support.parseVariantStatus(command.status(), VariantStatus.ACTIVE);
        ProductVariant variant = product.addVariant(
                sku,
                command.title(),
                command.priceCents(),
                command.currency(),
                support.writeAttributesJson(command.attributes()),
                status
        );

        Product saved = productRepository.save(product);
        projectionUpdater.syncProduct(saved);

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

        return support.toVariantResponse(variant);
    }
}
