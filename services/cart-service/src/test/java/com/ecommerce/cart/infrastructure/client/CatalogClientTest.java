package com.ecommerce.cart.infrastructure.client;

import com.ecommerce.cart.domain.exception.CatalogServiceUnavailableException;
import com.ecommerce.cart.domain.exception.InactiveSkuException;
import com.ecommerce.cart.domain.exception.SkuNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CatalogClientTest {

    private MockRestServiceServer server;
    private CatalogClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8083");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new CatalogClient(builder.build());
    }

    @Test
    void getActiveSkuReturnsSnapshotWhenActive() {
        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        String json = """
                {
                  "success": true,
                  "data": [
                    {
                      "productId": "%s",
                      "variantId": "%s",
                      "sku": "SKU-ACTIVE",
                      "productName": "Mechanical Keyboard",
                      "slug": "mechanical-keyboard",
                      "priceCents": 12900,
                      "currency": "USD",
                      "imageUrl": "https://cdn.example.com/kb.png",
                      "active": true
                    }
                  ],
                  "timestamp": "2026-11-28T20:00:00Z",
                  "correlationId": "corr-1"
                }
                """.formatted(productId, variantId);

        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"skus\":[\"SKU-ACTIVE\"]}"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        SkuSnapshotResponse snapshot = client.getActiveSku("SKU-ACTIVE");

        assertThat(snapshot.productId()).isEqualTo(productId);
        assertThat(snapshot.sku()).isEqualTo("SKU-ACTIVE");
        assertThat(snapshot.priceCents()).isEqualTo(12900L);
        assertThat(snapshot.active()).isTrue();
        server.verify();
    }

    @Test
    void getActiveSkuThrowsInactiveSkuExceptionWhenInactive() {
        String json = """
                {
                  "success": true,
                  "data": [
                    {
                      "productId": "%s",
                      "variantId": "%s",
                      "sku": "SKU-OFF",
                      "productName": "Retired Mouse",
                      "slug": "retired-mouse",
                      "priceCents": 1900,
                      "currency": "USD",
                      "imageUrl": null,
                      "active": false
                    }
                  ]
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getActiveSku("SKU-OFF"))
                .isInstanceOf(InactiveSkuException.class)
                .hasMessageContaining("SKU-OFF");
    }

    @Test
    void getActiveSkuThrowsSkuNotFoundWhenMissingOr404() {
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andRespond(withSuccess("{\"success\":true,\"data\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getActiveSku("SKU-UNKNOWN"))
                .isInstanceOf(SkuNotFoundException.class);

        server.reset();
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andRespond(withResourceNotFound());

        assertThatThrownBy(() -> client.getActiveSku("SKU-404"))
                .isInstanceOf(SkuNotFoundException.class);
    }

    @Test
    void throwsCatalogServiceUnavailableOnServerErrorOrFailedEnvelope() {
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.getActiveSku("SKU-ERR"))
                .isInstanceOf(CatalogServiceUnavailableException.class);

        server.reset();
        server.expect(requestTo("http://localhost:8083/api/v1/catalog/skus/batch"))
                .andRespond(withSuccess("{\"success\":false,\"data\":null}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getActiveSku("SKU-FAIL"))
                .isInstanceOf(CatalogServiceUnavailableException.class);
    }
}
