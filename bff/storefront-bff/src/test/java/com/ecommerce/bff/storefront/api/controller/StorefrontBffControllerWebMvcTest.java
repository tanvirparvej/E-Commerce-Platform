package com.ecommerce.bff.storefront.api.controller;

import com.ecommerce.bff.storefront.api.dto.CheckoutSummaryResponse;
import com.ecommerce.bff.storefront.api.dto.OrderDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.ProductDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.StorefrontHomeResponse;
import com.ecommerce.bff.storefront.application.StorefrontAggregationService;
import com.ecommerce.bff.storefront.domain.exception.DownstreamServiceException;
import com.ecommerce.bff.storefront.infrastructure.context.BffHeaderContextFilter;
import com.ecommerce.bff.storefront.infrastructure.config.SecurityConfig;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.common.web.ServletCorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = StorefrontBffController.class)
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class,
        ServletCorrelationIdFilter.class,
        BffHeaderContextFilter.class
})
class StorefrontBffControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private StorefrontAggregationService aggregationService;

    private static final UUID USER_ID = UUID.randomUUID();

    @Test
    void homeAndProductEndpointsArePublicAndPropagateCorrelationId() throws Exception {
        when(aggregationService.getHome(false, 12))
                .thenReturn(new StorefrontHomeResponse(List.of(), List.of(), 0, 0, false));
        when(aggregationService.getHome(true, 12))
                .thenReturn(new StorefrontHomeResponse(List.of(), List.of(), 2, 4, true));

        mockMvc.perform(get("/api/v1/bff/storefront/home")
                        .header(CorrelationIdConstants.HEADER_NAME, "corr-public-1"))
                .andExpect(status().isOk())
                .andExpect(header().string(CorrelationIdConstants.HEADER_NAME, "corr-public-1"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.correlationId").value("corr-public-1"))
                .andExpect(jsonPath("$.data.cartItemCount").value(0));

        mockMvc.perform(get("/api/v1/bff/storefront/home")
                        .header("X-Guest-Token", "guest-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cartItemCount").value(2))
                .andExpect(jsonPath("$.data.cartTotalQuantity").value(4));

        UUID productId = UUID.randomUUID();
        when(aggregationService.getProductDetail("mech-kb")).thenReturn(
                new ProductDetailBffResponse(
                        productId, "mech-kb", "Mechanical Keyboard", "Great", "/peripherals", "KeyCo",
                        12900L, 12900L, "USD", null, true, true, Map.of(), List.of(), List.of()
                )
        );

        mockMvc.perform(get("/api/v1/bff/storefront/products/{slug}", "mech-kb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.slug").value("mech-kb"))
                .andExpect(jsonPath("$.data.inventoryAvailable").value(true));
    }

    @Test
    void checkoutSummaryAndOrderEndpointsRequireAuthentication() throws Exception {
        UUID orderId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/bff/storefront/checkout-summary"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/bff/storefront/orders/{orderId}", orderId))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(aggregationService);

        when(aggregationService.getCheckoutSummary()).thenReturn(
                new CheckoutSummaryResponse(List.of(), 0, 0, 0L, "USD", List.of(), null, true, true, false, List.of(), false)
        );

        mockMvc.perform(get("/api/v1/bff/storefront/checkout-summary")
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.canCheckout").value(false));

        verify(aggregationService).getCheckoutSummary();

        when(aggregationService.getOrderDetail(orderId)).thenReturn(
                new OrderDetailBffResponse(
                        orderId, "ORD-1", USER_ID, "CONFIRMED", 1000L, 80L, 500L, 0L, 1580L, "USD",
                        null, List.of(), null, "COMPLETED", null, Instant.now(), Instant.now(),
                        null, false, null, false
                )
        );

        mockMvc.perform(get("/api/v1/bff/storefront/orders/{orderId}", orderId)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.orderNumber").value("ORD-1"))
                .andExpect(jsonPath("$.data.paymentAvailable").value(false))
                .andExpect(jsonPath("$.data.shippingAvailable").value(false));
    }

    @Test
    void mapsDomainExceptionsToRfc7807ProblemDetail() throws Exception {
        when(aggregationService.getProductDetail("missing"))
                .thenThrow(new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found for slug: missing"));

        mockMvc.perform(get("/api/v1/bff/storefront/products/{slug}", "missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_NOT_FOUND"));

        UUID orderId = UUID.randomUUID();
        when(aggregationService.getOrderDetail(orderId))
                .thenThrow(new DownstreamServiceException("order-service", "connection refused"));

        mockMvc.perform(get("/api/v1/bff/storefront/orders/{orderId}", orderId)
                        .with(jwt().jwt(j -> j.subject(USER_ID.toString()))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("DOWNSTREAM_SERVICE_UNAVAILABLE"));
    }
}
