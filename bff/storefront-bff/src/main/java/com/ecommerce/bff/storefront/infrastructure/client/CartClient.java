package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.CartDto;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Downstream RestClient adapter for cart-service.
 */
@Component
public class CartClient {

    private static final String SERVICE_NAME = "cart-service";
    private static final ParameterizedTypeReference<ApiResponse<CartDto>> CART_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient cartRestClient;

    public CartClient(RestClient cartRestClient) {
        this.cartRestClient = cartRestClient;
    }

    public CartDto getCartRequired() {
        return DownstreamClientSupport.executeRequired(
                SERVICE_NAME,
                "CART_NOT_FOUND",
                "Shopping cart not found",
                () -> cartRestClient.get()
                        .uri("/api/v1/cart")
                        .retrieve()
                        .body(CART_TYPE)
        );
    }

    public Optional<CartDto> getCartOptional() {
        return DownstreamClientSupport.executeOptional(
                SERVICE_NAME,
                () -> cartRestClient.get()
                        .uri("/api/v1/cart")
                        .retrieve()
                        .body(CART_TYPE)
        );
    }
}
