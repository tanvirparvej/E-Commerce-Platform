package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.context.BffRequestContext;
import com.ecommerce.bff.storefront.infrastructure.context.ContextPropagatingExecutor;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HeaderPropagationInterceptorTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
        BffRequestContext.clear();
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void propagatesCorrelationIdAuthorizationAndGuestTokenWhenPresent() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8085")
                .requestInterceptor(new HeaderPropagationInterceptor());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        MDC.put(CorrelationIdConstants.MDC_KEY, "corr-abc-123");
        BffRequestContext.set("Bearer jwt-token-xyz", "guest-token-999");

        server.expect(requestTo("http://localhost:8085/api/v1/cart"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(CorrelationIdConstants.HEADER_NAME, "corr-abc-123"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-token-xyz"))
                .andExpect(header(BffRequestContext.GUEST_TOKEN_HEADER, "guest-token-999"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        String response = client.get().uri("/api/v1/cart").retrieve().body(String.class);

        assertThat(response).isEqualTo("{}");
        server.verify();
    }

    @Test
    void omitsHeadersWhenAbsentOrBlank() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8083")
                .requestInterceptor(new HeaderPropagationInterceptor());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        MDC.put(CorrelationIdConstants.MDC_KEY, "   ");
        BffRequestContext.set("  ", null);

        server.expect(requestTo("http://localhost:8083/api/v1/catalog/categories/tree"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(headerDoesNotExist(CorrelationIdConstants.HEADER_NAME))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andExpect(headerDoesNotExist(BffRequestContext.GUEST_TOKEN_HEADER))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.get().uri("/api/v1/catalog/categories/tree").retrieve().body(String.class);
        server.verify();
    }

    @Test
    void fallsBackToServletRequestAndJwtSecurityContext() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:8082")
                .requestInterceptor(new HeaderPropagationInterceptor());
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(BffRequestContext.GUEST_TOKEN_HEADER, "guest-from-servlet");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        Jwt jwt = Jwt.withTokenValue("mock-jwt-value")
                .header("alg", "RS256")
                .subject("11111111-1111-1111-1111-111111111111")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        server.expect(requestTo("http://localhost:8082/api/v1/users/me/addresses"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer mock-jwt-value"))
                .andExpect(header(BffRequestContext.GUEST_TOKEN_HEADER, "guest-from-servlet"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.get().uri("/api/v1/users/me/addresses").retrieve().body(String.class);
        server.verify();
    }

    @Test
    void virtualThreadExecutorPropagatesMdcAndRequestHeaders() {
        MDC.put(CorrelationIdConstants.MDC_KEY, "vt-corr-777");
        BffRequestContext.set("Bearer vt-jwt", "vt-guest");

        AtomicBoolean isVirtual = new AtomicBoolean(false);
        AtomicReference<String> seenCorr = new AtomicReference<>();
        AtomicReference<String> seenAuth = new AtomicReference<>();
        AtomicReference<String> seenGuest = new AtomicReference<>();

        try (ContextPropagatingExecutor executor = new ContextPropagatingExecutor(Executors.newVirtualThreadPerTaskExecutor())) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                isVirtual.set(Thread.currentThread().isVirtual());
                seenCorr.set(MDC.get(CorrelationIdConstants.MDC_KEY));
                seenAuth.set(BffRequestContext.currentAuthorization());
                seenGuest.set(BffRequestContext.currentGuestToken());
            }, executor);
            future.join();
        }

        assertThat(isVirtual.get()).isTrue();
        assertThat(seenCorr.get()).isEqualTo("vt-corr-777");
        assertThat(seenAuth.get()).isEqualTo("Bearer vt-jwt");
        assertThat(seenGuest.get()).isEqualTo("vt-guest");
    }
}
