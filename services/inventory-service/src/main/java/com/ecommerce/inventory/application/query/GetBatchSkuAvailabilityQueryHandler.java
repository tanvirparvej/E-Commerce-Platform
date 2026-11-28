package com.ecommerce.inventory.application.query;

import com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse;
import com.ecommerce.inventory.domain.repository.InventoryReadRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read-side query handler for batch SKU availability lookups.
 */
@Component
public class GetBatchSkuAvailabilityQueryHandler {

    private final InventoryReadRepository inventoryReadRepository;

    public GetBatchSkuAvailabilityQueryHandler(InventoryReadRepository inventoryReadRepository) {
        this.inventoryReadRepository = inventoryReadRepository;
    }

    @Transactional(readOnly = true)
    public List<InventoryAvailabilityResponse> handle(GetBatchSkuAvailabilityQuery query) {
        if (query.skus() == null || query.skus().isEmpty()) {
            return List.of();
        }
        List<String> normalized = query.skus().stream()
                .filter(sku -> sku != null && !sku.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (normalized.isEmpty()) {
            return List.of();
        }
        return inventoryReadRepository.findAvailabilityBySkuIn(normalized);
    }
}
