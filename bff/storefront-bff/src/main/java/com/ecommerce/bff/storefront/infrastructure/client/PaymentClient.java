package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.client.dto.PaymentSummaryDto;
import com.ecommerce.common.api.ApiResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;
import java.util.UUID;

/**
 * Optional downstream RestClient adapter for payment-service with graceful degradation.
 */
@Component
public class PaymentClient {

    private static final String SERVICE_NAME = "payment-service";
    private static final ParameterizedTypeReference<ApiResponse<PaymentSummaryDto>> PAYMENT_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient paymentRestClient;

    public PaymentClient(RestClient paymentRestClient) {
        this.paymentRestClient = paymentRestClient;
    }

    public Optional<PaymentSummaryDto> getPaymentForOrderOptional(UUID orderId) {
        return DownstreamClientSupport.executeOptional(
                SERVICE_NAME,
                () -> paymentRestClient.get()
                        .uri("/api/v1/payments/orders/{orderId}", orderId)
                        .retrieve()
                        .body(PAYMENT_TYPE)
        );
    }
}
