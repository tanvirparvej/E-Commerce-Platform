package com.ecommerce.catalog.application.command;

import com.ecommerce.catalog.application.projection.ProductProjectionUpdater;
import com.ecommerce.catalog.domain.exception.ProductNotFoundException;
import com.ecommerce.catalog.domain.model.Product;
import com.ecommerce.catalog.domain.repository.ProductWriteRepository;
import com.ecommerce.catalog.infrastructure.messaging.CatalogTopicConstants;
import com.ecommerce.catalog.infrastructure.messaging.event.ProductUpdatedPayload;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeleteProductCommandHandler {

    private final ProductWriteRepository productRepository;
    private final ProductProjectionUpdater projectionUpdater;
    private final CatalogCommandSupport support;

    public DeleteProductCommandHandler(
            ProductWriteRepository productRepository,
            ProductProjectionUpdater projectionUpdater,
            CatalogCommandSupport support
    ) {
        this.productRepository = productRepository;
        this.projectionUpdater = projectionUpdater;
        this.support = support;
    }

    @Transactional
    public void handle(DeleteProductCommand command) {
        Product product = productRepository.findDetailedById(command.productId())
                .orElseThrow(() -> new ProductNotFoundException(command.productId()));

        product.archive();
        Product saved = productRepository.save(product);

        projectionUpdater.deleteProduct(saved.getId(), saved.getSlug());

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
    }
}
