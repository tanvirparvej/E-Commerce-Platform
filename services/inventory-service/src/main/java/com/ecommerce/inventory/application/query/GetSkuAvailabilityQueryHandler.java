package com.ecommerce.inventory.application.query;

import com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse;
import com.ecommerce.inventory.domain.exception.InventoryNotFoundException;
import com.ecommerce.inventory.domain.repository.InventoryReadRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-side query handler for single-SKU stock availability.
 */
@Component
public class GetSkuAvailabilityQueryHandler {

    private final InventoryReadRepository inventoryReadRepository;

    public GetSkuAvailabilityQueryHandler(InventoryReadRepository inventoryReadRepository) {
        this.inventoryReadRepository = inventoryReadRepository;
    }

    @Transactional(readOnly = true)
    public InventoryAvailabilityResponse handle(GetSkuAvailabilityQuery query) {
        String normalizedSku = query.sku() != null ? query.sku().trim() : "";
        return inventoryReadRepository.findAvailabilityBySku(normalizedSku)
                .orElseThrow(() -> new InventoryNotFoundException(normalizedSku));
    }
}
