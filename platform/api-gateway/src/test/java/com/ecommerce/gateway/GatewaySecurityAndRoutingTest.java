package com.ecommerce.gateway;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "management.health.redis.enabled=false"
        }
)
@AutoConfigureWebTestClient
class GatewaySecurityAndRoutingTest {

    private static DisposableServer downstreamMockServer;

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private ReactiveJwtDecoder jwtDecoder;

    @MockitoBean
    private ReactiveStringRedisTemplate redisTemplate;

    @MockitoBean
    private RedisRateLimiter redisRateLimiter;

    @BeforeAll
    static void startDownstreamMock() {
        downstreamMockServer = HttpServer.create()
                .port(0)
                .handle((req, res) -> {
                    String corr = req.requestHeaders().get(CorrelationIdConstants.HEADER_NAME);
                    if (corr != null) {
                        res.header("X-Downstream-Correlation-ID", corr);
                    }
                    return res.status(200)
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                            .sendString(Mono.just("{\"ok\":true,\"path\":\"" + req.uri() + "\"}"));
                })
                .bindNow();
    }

    @AfterAll
    static void stopDownstreamMock() {
        if (downstreamMockServer != null) {
            downstreamMockServer.disposeNow();
        }
    }

    @DynamicPropertySource
    static void overrideServiceUris(DynamicPropertyRegistry registry) {
        String baseUrl = "http://localhost:" + downstreamMockServer.port();
        registry.add("AUTH_SERVICE_URI", () -> baseUrl);
        registry.add("USER_SERVICE_URI", () -> baseUrl);
        registry.add("CATALOG_SERVICE_URI", () -> baseUrl);
        registry.add("INVENTORY_SERVICE_URI", () -> baseUrl);
        registry.add("CART_SERVICE_URI", () -> baseUrl);
        registry.add("ORDER_SERVICE_URI", () -> baseUrl);
        registry.add("PAYMENT_SERVICE_URI", () -> baseUrl);
        registry.add("NOTIFICATION_SERVICE_URI", () -> baseUrl);
        registry.add("SHIPPING_SERVICE_URI", () -> baseUrl);
        registry.add("STOREFRONT_BFF_URI", () -> baseUrl);
    }

    @BeforeEach
    void setUpMocks() {
        when(redisRateLimiter.isAllowed(anyString(), anyString()))
                .thenReturn(Mono.just(new RateLimiter.Response(true, Map.of("X-RateLimit-Remaining", "99"))));
        when(redisTemplate.hasKey(anyString())).thenReturn(Mono.just(false));

        Jwt validJwt = Jwt.withTokenValue("valid-token")
                .header("alg", "RS256")
                .subject("11111111-1111-1111-1111-111111111111")
                .claim("email", "buyer@example.com")
                .claim("roles", List.of("ROLE_CUSTOMER"))
                .jti("jti-valid-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();
        Jwt revokedJwt = Jwt.withTokenValue("revoked-token")
                .header("alg", "RS256")
                .subject("11111111-1111-1111-1111-111111111111")
                .jti("jti-revoked-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();

        when(jwtDecoder.decode("valid-token")).thenReturn(Mono.just(validJwt));
        when(jwtDecoder.decode("revoked-token")).thenReturn(Mono.just(revokedJwt));
        when(redisTemplate.hasKey("auth:blacklist:jti-revoked-1")).thenReturn(Mono.just(true));
    }

    @Test
    void permitsPublicRoutesWithoutJwt() {
        webTestClient.post().uri("/api/v1/auth/login")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists(CorrelationIdConstants.HEADER_NAME)
                .expectHeader().exists("X-Downstream-Correlation-ID");

        webTestClient.get().uri("/.well-known/jwks.json")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/api/v1/catalog/products")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/api/v1/inventory/skus/SKU-001")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/api/v1/cart")
                .exchange()
                .expectStatus().isOk();

        webTestClient.post().uri("/api/v1/cart/items")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/api/v1/bff/storefront/products/sample-slug")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/api/v1/bff/storefront/home")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/v3/api-docs")
                .exchange()
                .expectStatus().isOk();

        webTestClient.get().uri("/swagger-ui.html")
                .exchange()
                .expectStatus().is3xxRedirection();
    }

    @Test
    void requiresJwtForProtectedRoutesAndCartMergeAndNonGetCatalogOrInventory() {
        webTestClient.post().uri("/api/v1/cart/merge")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.post().uri("/api/v1/catalog/skus/batch")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.post().uri("/api/v1/admin/products")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.post().uri("/api/v1/admin/inventory/adjust")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get().uri("/api/v1/orders")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get().uri("/api/v1/users/me")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get().uri("/api/v1/payments/orders/123")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get().uri("/api/v1/notifications/me")
                .exchange()
                .expectStatus().isUnauthorized();

        webTestClient.get().uri("/api/v1/shipments/orders/123")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void allowsProtectedRouteWithValidNonBlacklistedJwtAndPropagatesCorrelationId() {
        webTestClient.post().uri("/api/v1/cart/merge")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .header(CorrelationIdConstants.HEADER_NAME, "corr-gateway-test-42")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(CorrelationIdConstants.HEADER_NAME, "corr-gateway-test-42")
                .expectHeader().valueEquals("X-Downstream-Correlation-ID", "corr-gateway-test-42");

        webTestClient.get().uri("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer valid-token")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().value(CorrelationIdConstants.HEADER_NAME, value -> assertThat(value).isNotBlank());
    }

    @Test
    void rejectsRevokedJwtWith401ProblemDetail() {
        webTestClient.get().uri("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer revoked-token")
                .header(CorrelationIdConstants.HEADER_NAME, "corr-revoked-gw")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectHeader().valueEquals(CorrelationIdConstants.HEADER_NAME, "corr-revoked-gw")
                .expectBody()
                .jsonPath("$.status").isEqualTo(401)
                .jsonPath("$.errorCode").isEqualTo("TOKEN_REVOKED")
                .jsonPath("$.correlationId").isEqualTo("corr-revoked-gw");
    }

    @Test
    void allowsCorsPreflightFromAngularOrigin() {
        webTestClient.options().uri("http://localhost:8080/api/v1/orders")
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type,X-Correlation-ID")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200")
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");

        webTestClient.get().uri("http://localhost:8080/api/v1/catalog/products")
                .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200")
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
    }
}
