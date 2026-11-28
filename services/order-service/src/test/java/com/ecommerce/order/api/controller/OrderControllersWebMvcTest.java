package com.ecommerce.order.api.controller;

import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.order.api.dto.CreateOrderRequest;
import com.ecommerce.order.api.dto.OrderDetailResponse;
import com.ecommerce.order.api.dto.OrderItemRequest;
import com.ecommerce.order.api.dto.OrderItemResponse;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.api.dto.OrderSummaryResponse;
import com.ecommerce.order.api.dto.ShippingAddressDto;
import com.ecommerce.order.application.command.CancelOrderCommandHandler;
import com.ecommerce.order.application.command.CreateOrderCommandHandler;
import com.ecommerce.order.application.query.AdminListOrdersQueryHandler;
import com.ecommerce.order.application.query.GetOrderDetailQueryHandler;
import com.ecommerce.order.application.query.ListUserOrdersQueryHandler;
import com.ecommerce.order.domain.exception.MissingIdempotencyKeyException;
import com.ecommerce.order.domain.model.OrderStatus;
import com.ecommerce.order.infrastructure.config.SecurityConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        OrderCommandController.class,
        OrderQueryController.class,
        AdminOrderQueryController.class
})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class OrderControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private CreateOrderCommandHandler createOrderCommandHandler;

    @MockitoBean
    private CancelOrderCommandHandler cancelOrderCommandHandler;

    @MockitoBean
    private ListUserOrdersQueryHandler listUserOrdersQueryHandler;

    @MockitoBean
    private GetOrderDetailQueryHandler getOrderDetailQueryHandler;

    @MockitoBean
    private AdminListOrdersQueryHandler adminListOrdersQueryHandler;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final ShippingAddressDto ADDRESS = new ShippingAddressDto(
            "Jane Doe", "123 Market St", null, "Austin", "TX", "78701", "US", "555-0100"
    );

    @Test
    void createOrderReturns202AcceptedWithValidJwtAndIdempotencyKey() throws Exception {
        UUID orderId = UUID.randomUUID();
        OrderResponse response = new OrderResponse(
                orderId, "ORD-20261128-0001", USER_ID, OrderStatus.PENDING,
                5000L, 0L, 0L, 0L, 5000L, "USD",
                List.of(new OrderItemResponse("SKU-1", "Widget", 5000L, 1, 5000L)),
                Instant.now()
        );
        when(createOrderCommandHandler.handle(any())).thenReturn(response);

        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-1", 1)),
                ADDRESS,
                "USD"
        );

        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()).claim("roles", List.of("ROLE_CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void createOrderWithoutIdempotencyKeyReturnsProblemDetail400() throws Exception {
        when(createOrderCommandHandler.handle(any())).thenThrow(new MissingIdempotencyKeyException());

        CreateOrderRequest request = new CreateOrderRequest(
                List.of(new OrderItemRequest("SKU-1", 1)),
                ADDRESS,
                "USD"
        );

        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MISSING_IDEMPOTENCY_KEY"));
    }

    @Test
    void userOrdersEndpointsRequireAuthenticationAndReturnSummaryAndDetail() throws Exception {
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized());

        UUID orderId = UUID.randomUUID();
        when(listUserOrdersQueryHandler.handle(any())).thenReturn(new PageResponse<>(
                List.of(new OrderSummaryResponse(orderId, "ORD-1", USER_ID, OrderStatus.CONFIRMED, 1, 5000L, "Widget", null, null, Instant.now())),
                0, 20, 1, 1, true
        ));
        when(getOrderDetailQueryHandler.handle(any())).thenReturn(new OrderDetailResponse(
                orderId, "ORD-1", USER_ID, OrderStatus.CONFIRMED, 5000L, 0L, 0L, 0L, 5000L,
                "USD", ADDRESS, List.of(), null, "FULFILLMENT_PENDING", null, Instant.now(), Instant.now()
        ));

        mockMvc.perform(get("/api/v1/orders")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].orderNumber").value("ORD-1"));

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId)
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sagaStep").value("FULFILLMENT_PENDING"));
    }

    @Test
    void adminOrdersRequiresRoleAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/admin/orders")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());

        when(adminListOrdersQueryHandler.handle(any())).thenReturn(
                new PageResponse<>(List.of(), 0, 20, 0, 0, true)
        );

        mockMvc.perform(get("/api/v1/admin/orders")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
