package com.ecommerce.gateway.config;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Stateless WebFlux OAuth2 Resource Server security and CORS configuration for the API Gateway.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String DEFAULT_LOCAL_ORIGIN = "http://localhost:4200";

    private final List<String> allowedOrigins;

    public SecurityConfig(
            @Value("${gateway.cors.allowed-origins:" + DEFAULT_LOCAL_ORIGIN + "}") List<String> allowedOrigins
    ) {
        Set<String> origins = new LinkedHashSet<>();
        origins.add(DEFAULT_LOCAL_ORIGIN);
        if (allowedOrigins != null) {
            allowedOrigins.stream()
                    .map(String::trim)
                    .filter(origin -> !origin.isBlank())
                    .forEach(origins::add);
        }
        this.allowedOrigins = List.copyOf(origins);
    }

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/api/v1/auth/**", "/.well-known/jwks.json").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/catalog/**", "/api/v1/inventory/**").permitAll()
                        .pathMatchers("/api/v1/cart/merge").authenticated()
                        .pathMatchers("/api/v1/cart/**").permitAll()
                        .pathMatchers(HttpMethod.GET,
                                "/api/v1/bff/storefront/products/**",
                                "/api/v1/bff/storefront/home"
                        ).permitAll()
                        .pathMatchers("/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of(CorrelationIdConstants.HEADER_NAME, "Location"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
