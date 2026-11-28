package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.api.dto.VariantWriteResponse;
import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.exception.VariantNotFoundException;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.model.ProductVariant;
import com.ecommerce.catalog.domain.model.VariantStatus;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.ecommerce.catalog.infrastructure.messaging.event.ProductUpdatedPayload;
import com.ecommerce.catalog.infrastructure.messaging.event.SkuPriceChangedPayload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateVariantCommandHandler {

    private final ProductWriteRepository productRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public UpdateVariantCommandHandler(
            ProductWriteRepository productRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.productRepository = productRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public VariantWriteResponse handle(UpdateVariantCommand command) {
        Product product = productRepository.findDetailedById(command.productId())
                .orElseThrow(() -> new ProductNotFoundException(command.productId()));

        ProductVariant variant = product.findVariant(command.variantId())
                .orElseThrow(() -> new VariantNotFoundException(command.productId(), command.variantId()));

        VariantStatus status = support.parseVariantStatus(command.status(), variant.getStatus());
        long previousPriceCents = variant.updateDetails(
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

        if (previousPriceCents != variant.getPriceCents()) {
            support.enqueueOutboxEvent(
                    "ProductVariant",
                    variant.getId(),
                    CatalogTopicConstants.SKU_PRICE_CHANGED,
                    new SkuPriceChangedPayload(
                            saved.getId(),
                            variant.getId(),
                            variant.getSku(),
                            previousPriceCents,
                            variant.getPriceCents(),
                            variant.getCurrency()
                    )
            );
        }

        return support.toVariantResponse(variant);
    }
}
