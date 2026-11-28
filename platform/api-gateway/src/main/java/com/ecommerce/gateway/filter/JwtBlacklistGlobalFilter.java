package com.ecommerce.gateway.filter;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

/**
 * Rejects authenticated requests whose JWT ID (jti) has been revoked in Redis.
 */
@Component
public class JwtBlacklistGlobalFilter implements GlobalFilter, Ordered {

    public static final String BLACKLIST_KEY_PREFIX = "auth:blacklist:";
    public static final String ERROR_CODE_TOKEN_REVOKED = "TOKEN_REVOKED";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public JwtBlacklistGlobalFilter(ReactiveStringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.getPrincipal()
                .ofType(JwtAuthenticationToken.class)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(optionalAuth -> {
                    if (optionalAuth.isEmpty()) {
                        return chain.filter(exchange);
                    }
                    String jti = optionalAuth.get().getToken().getId();
                    if (jti == null || jti.isBlank()) {
                        return chain.filter(exchange);
                    }
                    return redisTemplate.hasKey(BLACKLIST_KEY_PREFIX + jti)
                            .defaultIfEmpty(false)
                            .flatMap(blacklisted -> Boolean.TRUE.equals(blacklisted)
                                    ? writeRevokedResponse(exchange)
                                    : chain.filter(exchange));
                });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    private Mono<Void> writeRevokedResponse(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                "JWT token has been revoked"
        );
        problem.setTitle(HttpStatus.UNAUTHORIZED.getReasonPhrase());
        problem.setInstance(URI.create(exchange.getRequest().getPath().value()));
        problem.setProperty("errorCode", ERROR_CODE_TOKEN_REVOKED);
        problem.setProperty("correlationId",
                exchange.getRequest().getHeaders().getFirst(CorrelationIdConstants.HEADER_NAME));
        problem.setProperty("timestamp", Instant.now());

        byte[] payload = serializeProblem(problem);
        DataBuffer buffer = response.bufferFactory().wrap(payload);
        return response.writeWith(Mono.just(buffer));
    }

    private byte[] serializeProblem(ProblemDetail problem) {
        try {
            return objectMapper.writeValueAsBytes(problem);
        } catch (JsonProcessingException ex) {
            String fallback = "{\"status\":401,\"title\":\"Unauthorized\",\"detail\":\"JWT token has been revoked\",\"errorCode\":\"TOKEN_REVOKED\"}";
            return fallback.getBytes(StandardCharsets.UTF_8);
        }
    }
}
