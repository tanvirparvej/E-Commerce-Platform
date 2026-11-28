package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.BatchSkuRequest;
import com.ecommerce.bff.storefront.infrastructure.client.dto.InventoryAvailabilityDto;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Downstream RestClient adapter for inventory-service with graceful degradation.
 */
@Component
public class InventoryClient {

    private static final String SERVICE_NAME = "inventory-service";
    private static final ParameterizedTypeReference<ApiResponse<List<InventoryAvailabilityDto>>> BATCH_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient inventoryRestClient;

    public InventoryClient(RestClient inventoryRestClient) {
        this.inventoryRestClient = inventoryRestClient;
    }

    public Optional<Map<String, InventoryAvailabilityDto>> getBatchAvailabilityOptional(List<String> skus) {
        List<String> distinctSkus = skus == null ? List.of() : skus.stream()
                .filter(s -> s != null && !s.isBlank())
                .distinct()
                .toList();
        if (distinctSkus.isEmpty()) {
            return Optional.of(Map.of());
        }

        return DownstreamClientSupport.executeOptional(
                SERVICE_NAME,
                () -> inventoryRestClient.post()
                        .uri("/api/v1/inventory/skus/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new BatchSkuRequest(distinctSkus))
                        .retrieve()
                        .body(BATCH_TYPE)
        ).map(items -> items.stream()
                .filter(item -> item.sku() != null)
                .collect(Collectors.toMap(
                        InventoryAvailabilityDto::sku,
                        Function.identity(),
                        (first, second) -> first
                )));
    }
}
