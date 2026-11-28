package com.ecommerce.cart.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3.1 metadata for cart-service.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI cartOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Cart Service API")
                        .version("v1")
                        .description("Redis-backed shopping cart API for authenticated users and guest tokens"));
    }
}
