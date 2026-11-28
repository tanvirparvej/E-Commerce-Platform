package com.ecommerce.gateway.filter;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ReactiveCorrelationIdFilterTest {

    private final ReactiveCorrelationIdFilter filter = new ReactiveCorrelationIdFilter();

    @Test
    void hasHighestPrecedence() {
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }

    @Test
    void generatesCorrelationIdWhenMissingAndPropagatesToRequestAndResponse() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/catalog/products").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> capturedExchange = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            capturedExchange.set(ex);
            return Mono.empty();
        };

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        String downstreamId = capturedExchange.get().getRequest().getHeaders()
                .getFirst(CorrelationIdConstants.HEADER_NAME);
        String responseId = exchange.getResponse().getHeaders()
                .getFirst(CorrelationIdConstants.HEADER_NAME);

        assertThat(downstreamId).isNotBlank();
        assertThat(UUID.fromString(downstreamId)).isNotNull();
        assertThat(responseId).isEqualTo(downstreamId);
    }

    @Test
    void preservesExistingCorrelationIdHeader() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/orders")
                .header(CorrelationIdConstants.HEADER_NAME, "  req-corr-999  ")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        AtomicReference<ServerWebExchange> capturedExchange = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            capturedExchange.set(ex);
            return Mono.empty();
        };

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(capturedExchange.get().getRequest().getHeaders().getFirst(CorrelationIdConstants.HEADER_NAME))
                .isEqualTo("req-corr-999");
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdConstants.HEADER_NAME))
                .isEqualTo("req-corr-999");
    }
}
