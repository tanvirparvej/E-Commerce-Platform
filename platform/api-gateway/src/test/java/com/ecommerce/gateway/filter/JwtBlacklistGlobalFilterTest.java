package com.ecommerce.gateway.filter;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtBlacklistGlobalFilterTest {

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    private ObjectMapper objectMapper;
    private JwtBlacklistGlobalFilter filter;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class);
        filter = new JwtBlacklistGlobalFilter(redisTemplate, objectMapper);
    }

    @Test
    void allowsAnonymousRequestWithoutCheckingRedis() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/catalog/products").build()
        );
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chainCalled.set(true);
            return Mono.empty();
        };

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(chainCalled).isTrue();
        verifyNoInteractions(redisTemplate);
    }

    @Test
    void allowsNonBlacklistedJwtRequest() {
        Jwt jwt = createJwt("user-123", "jti-active");
        MockServerWebExchange baseExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders").build()
        );
        ServerWebExchange authenticatedExchange = baseExchange.mutate()
                .principal(Mono.just(new JwtAuthenticationToken(jwt)))
                .build();

        when(redisTemplate.hasKey("auth:blacklist:jti-active")).thenReturn(Mono.just(false));

        AtomicBoolean chainCalled = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chainCalled.set(true);
            return Mono.empty();
        };

        StepVerifier.create(filter.filter(authenticatedExchange, chain))
                .verifyComplete();

        assertThat(chainCalled).isTrue();
        verify(redisTemplate).hasKey("auth:blacklist:jti-active");
    }

    @Test
    void rejectsBlacklistedJwtWith401ProblemDetail() throws Exception {
        Jwt jwt = createJwt("user-123", "jti-revoked");
        MockServerWebExchange baseExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders")
                        .header(CorrelationIdConstants.HEADER_NAME, "corr-revoked-1")
                        .build()
        );
        ServerWebExchange authenticatedExchange = baseExchange.mutate()
                .principal(Mono.just(new JwtAuthenticationToken(jwt)))
                .build();

        when(redisTemplate.hasKey("auth:blacklist:jti-revoked")).thenReturn(Mono.just(true));

        AtomicBoolean chainCalled = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chainCalled.set(true);
            return Mono.empty();
        };

        StepVerifier.create(filter.filter(authenticatedExchange, chain))
                .verifyComplete();

        assertThat(chainCalled).isFalse();
        assertThat(baseExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(baseExchange.getResponse().getHeaders().getContentType())
                .isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);

        String body = baseExchange.getResponse().getBodyAsString().block();
        JsonNode json = objectMapper.readTree(body);
        assertThat(json.get("status").asInt()).isEqualTo(401);
        assertThat(json.get("errorCode").asText()).isEqualTo(JwtBlacklistGlobalFilter.ERROR_CODE_TOKEN_REVOKED);
        assertThat(json.get("correlationId").asText()).isEqualTo("corr-revoked-1");
        assertThat(json.get("instance").asText()).isEqualTo("/api/v1/orders");
    }

    private Jwt createJwt(String subject, String jti) {
        return Jwt.withTokenValue("token-value")
                .header("alg", "RS256")
                .subject(subject)
                .jti(jti)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();
    }
}
