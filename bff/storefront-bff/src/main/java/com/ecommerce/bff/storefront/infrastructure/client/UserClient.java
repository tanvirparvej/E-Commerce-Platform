package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.UserAddressDto;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

/**
 * Downstream RestClient adapter for user-service.
 */
@Component
public class UserClient {

    private static final String SERVICE_NAME = "user-service";
    private static final ParameterizedTypeReference<ApiResponse<List<UserAddressDto>>> ADDRESSES_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient userRestClient;

    public UserClient(RestClient userRestClient) {
        this.userRestClient = userRestClient;
    }

    public Optional<List<UserAddressDto>> getMyAddressesOptional() {
        return DownstreamClientSupport.executeOptional(
                SERVICE_NAME,
                () -> userRestClient.get()
                        .uri("/api/v1/users/me/addresses")
                        .retrieve()
                        .body(ADDRESSES_TYPE)
        );
    }
}
