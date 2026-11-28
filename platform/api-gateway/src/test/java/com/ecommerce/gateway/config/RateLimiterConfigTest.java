package com.ecommerce.gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterConfigTest {

    private final RateLimiterConfig config = new RateLimiterConfig();
    private final KeyResolver keyResolver = config.userOrIpKeyResolver();

    @Test
    void keyResolverBeanIsMarkedPrimary() throws NoSuchMethodException {
        Method method = RateLimiterConfig.class.getMethod("userOrIpKeyResolver");
        assertThat(method.isAnnotationPresent(Primary.class)).isTrue();
    }

    @Test
    void resolvesJwtSubjectWhenAuthenticated() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("550e8400-e29b-41d4-a716-446655440000")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .build();
        ServerWebExchange exchange = MockServerWebExchange.from(
                        MockServerHttpRequest.get("/api/v1/orders").build()
                )
                .mutate()
                .principal(Mono.just(new JwtAuthenticationToken(jwt)))
                .build();

        StepVerifier.create(keyResolver.resolve(exchange))
                .expectNext("user:550e8400-e29b-41d4-a716-446655440000")
                .verifyComplete();
    }

    @Test
    void resolvesFirstXForwardedForIpWhenUnauthenticated() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/catalog/products")
                        .header("X-Forwarded-For", "203.0.113.10, 10.0.0.5")
                        .remoteAddress(new InetSocketAddress("127.0.0.1", 55000))
                        .build()
        );

        StepVerifier.create(keyResolver.resolve(exchange))
                .expectNext("ip:203.0.113.10")
                .verifyComplete();
    }

    @Test
    void resolvesRemoteAddressWhenNoForwardedHeader() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/catalog/products")
                        .remoteAddress(new InetSocketAddress("192.168.1.42", 55000))
                        .build()
        );

        StepVerifier.create(keyResolver.resolve(exchange))
                .expectNext("ip:192.168.1.42")
                .verifyComplete();
    }

    @Test
    void resolvesUnknownWhenNoAddressAvailable() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/catalog/products").build()
        );

        StepVerifier.create(keyResolver.resolve(exchange))
                .expectNext("ip:unknown")
                .verifyComplete();
    }
}
