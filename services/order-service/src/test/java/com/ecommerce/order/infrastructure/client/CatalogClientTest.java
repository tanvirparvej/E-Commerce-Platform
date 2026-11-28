package com.ecommerce.order.infrastructure.client;

import com.ecommerce.order.domain.exception.CatalogLookupException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.POST;

class CatalogClientTest {

    @Test
    void fetchesBatchSkuSnapshotsFromCatalogService() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CatalogClient client = new CatalogClient(builder.build(), "http://localhost:8083");

        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        String json = """
                {
                  "success": true,
                  "data": [
                    {
                      "productId": "%s",
                      "variantId": "%s",
                      "sku": "SKU-HEADPHONES",
                      "productName": "Studio Headphones",
                      "slug": "studio-headphones",
                      "priceCents": 19900,
                      "currency": "USD",
                      "imageUrl": "https://cdn.example.com/hp.png",
                      "active": true
                    }
                  ],
                  "timestamp": "2026-11-28T20:00:00Z",
                  "correlationId": "corr-1"
                }
                """.formatted(productId, variantId);

        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andExpect(method(POST))
                .andExpect(content().json("{\"skus\":[\"SKU-HEADPHONES\"]}"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<SkuSnapshotResponse> result = client.fetchSkusBatch(List.of("SKU-HEADPHONES"));

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().priceCents()).isEqualTo(19900L);
        assertThat(result.getFirst().active()).isTrue();
        server.verify();
    }

    @Test
    void wrapsCatalogServerErrorsInCatalogLookupException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CatalogClient client = new CatalogClient(builder.build(), "http://localhost:8083");

        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.fetchSkusBatch(List.of("SKU-1")))
                .isInstanceOf(CatalogLookupException.class);
    }
}
