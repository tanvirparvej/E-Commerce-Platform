package com.ecommerce.bff.storefront.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3.1 metadata for storefront-bff.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI storefrontBffOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Storefront BFF API")
                        .version("v1")
                        .description("Backend-for-Frontend aggregating catalog, inventory, cart, user, order, payment, and shipping views"));
    }
}
