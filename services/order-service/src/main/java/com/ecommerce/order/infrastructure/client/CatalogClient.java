package com.ecommerce.order.infrastructure.client;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.order.domain.exception.CatalogLookupException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Collections;
import java.util.List;

/**
 * Synchronous REST client calling catalog-service for authoritative SKU price snapshots.
 */
@Component
public class CatalogClient {

    private static final ParameterizedTypeReference<ApiResponse<List<SkuSnapshotResponse>>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;
    private final String catalogBaseUrl;

    public CatalogClient(
            RestClient restClient,
            @Value("${services.catalog.url:http://localhost:8083}") String catalogBaseUrl
    ) {
        this.restClient = restClient;
        this.catalogBaseUrl = catalogBaseUrl;
    }

    public List<SkuSnapshotResponse> fetchSkusBatch(List<String> skus) {
        if (skus == null || skus.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            ApiResponse<List<SkuSnapshotResponse>> response = restClient.post()
                    .uri(catalogBaseUrl + "/api/v1/catalog/skus/batch")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new SkuBatchRequest(skus))
                    .retrieve()
                    .body(RESPONSE_TYPE);

            if (response == null || !response.success() || response.data() == null) {
                throw new CatalogLookupException("Catalog service returned an empty or unsuccessful SKU batch response");
            }
            return response.data();
        } catch (RestClientException ex) {
            throw new CatalogLookupException("Failed to fetch SKU snapshots from catalog-service: " + ex.getMessage());
        }
    }
}
