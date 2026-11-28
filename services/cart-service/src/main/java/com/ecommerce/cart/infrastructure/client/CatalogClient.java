package com.ecommerce.cart.infrastructure.client;

import com.ecommerce.cart.domain.exception.CatalogServiceUnavailableException;
import com.ecommerce.cart.domain.exception.InactiveSkuException;
import com.ecommerce.cart.domain.exception.SkuNotFoundException;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Synchronous client for catalog-service SKU batch verification and metadata refresh.
 */
@Component
public class CatalogClient {

    private static final String BATCH_SKUS_PATH = "/api/v1/catalog/skus/batch";
    private static final ParameterizedTypeReference<ApiResponse<List<SkuSnapshotResponse>>> BATCH_RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient catalogRestClient;

    public CatalogClient(RestClient catalogRestClient) {
        this.catalogRestClient = catalogRestClient;
    }

    /**
     * Fetches and validates a single active SKU snapshot from catalog-service.
     */
    public SkuSnapshotResponse getActiveSku(String sku) {
        List<SkuSnapshotResponse> snapshots = fetchBatch(List.of(sku));
        SkuSnapshotResponse match = snapshots.stream()
                .filter(s -> s.sku() != null && s.sku().equals(sku))
                .findFirst()
                .orElseThrow(() -> new SkuNotFoundException(sku));

        if (!match.active()) {
            throw new InactiveSkuException(sku);
        }
        return match;
    }

    public List<SkuSnapshotResponse> fetchBatch(List<String> skus) {
        try {
            ApiResponse<List<SkuSnapshotResponse>> response = catalogRestClient.post()
                    .uri(BATCH_SKUS_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new BatchSkuLookupRequest(skus))
                    .retrieve()
                    .body(BATCH_RESPONSE_TYPE);

            if (response == null || !response.success() || response.data() == null) {
                throw new CatalogServiceUnavailableException("Catalog service returned an empty or unsuccessful response");
            }
            return response.data();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                return List.of();
            }
            throw new CatalogServiceUnavailableException(
                    "Catalog service rejected SKU lookup with status " + ex.getStatusCode().value()
            );
        } catch (RestClientException ex) {
            throw new CatalogServiceUnavailableException("Failed to reach catalog-service: " + ex.getMessage());
        }
    }
}
