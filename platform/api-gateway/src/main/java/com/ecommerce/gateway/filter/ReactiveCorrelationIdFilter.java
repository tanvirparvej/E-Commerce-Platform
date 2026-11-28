package com.ecommerce.gateway.filter;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Ensures every incoming request has an X-Correlation-ID header and echoes it on the response.
 */
@Component
public class ReactiveCorrelationIdFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(CorrelationIdConstants.HEADER_NAME);
        String correlationId = CorrelationIdConstants.getOrGenerate(incoming);

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(CorrelationIdConstants.HEADER_NAME, correlationId)
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(mutatedRequest)
                .build();

        mutatedExchange.getResponse().getHeaders().set(CorrelationIdConstants.HEADER_NAME, correlationId);
        return chain.filter(mutatedExchange);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
