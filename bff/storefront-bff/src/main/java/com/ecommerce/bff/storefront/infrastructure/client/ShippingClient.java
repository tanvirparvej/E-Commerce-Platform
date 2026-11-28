package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.ShipmentSummaryDto;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Optional downstream RestClient adapter for shipping-service with graceful degradation.
 */
@Component
public class ShippingClient {

    private static final String SERVICE_NAME = "shipping-service";
    private static final ParameterizedTypeReference<ApiResponse<ShipmentSummaryDto>> SHIPMENT_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient shippingRestClient;

    public ShippingClient(RestClient shippingRestClient) {
        this.shippingRestClient = shippingRestClient;
    }

    public Optional<ShipmentSummaryDto> getShipmentForOrderOptional(UUID orderId) {
        return DownstreamClientSupport.executeOptional(
                SERVICE_NAME,
                () -> shippingRestClient.get()
                        .uri("/api/v1/shipments/orders/{orderId}", orderId)
                        .retrieve()
                        .body(SHIPMENT_TYPE)
        );
    }
}
