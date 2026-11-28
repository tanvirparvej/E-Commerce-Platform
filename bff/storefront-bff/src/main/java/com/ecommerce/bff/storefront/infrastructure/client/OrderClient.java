package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.OrderDetailDto;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/**
 * Downstream RestClient adapter for order-service.
 */
@Component
public class OrderClient {

    private static final String SERVICE_NAME = "order-service";
    private static final ParameterizedTypeReference<ApiResponse<OrderDetailDto>> ORDER_DETAIL_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient orderRestClient;

    public OrderClient(RestClient orderRestClient) {
        this.orderRestClient = orderRestClient;
    }

    public OrderDetailDto getOrderDetail(UUID orderId) {
        return DownstreamClientSupport.executeRequired(
                SERVICE_NAME,
                "ORDER_NOT_FOUND",
                "Order not found: " + orderId,
                () -> orderRestClient.get()
                        .uri("/api/v1/orders/{orderId}", orderId)
                        .retrieve()
                        .body(ORDER_DETAIL_TYPE)
        );
    }
}
