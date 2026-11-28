package com.ecommerce.shipping.api.controller;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.shipping.api.dto.ShipmentEventResponse;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.api.dto.UpdateShipmentStatusRequest;
import com.ecommerce.shipping.application.command.UpdateShipmentStatusCommandHandler;
import com.ecommerce.shipping.application.query.GetShipmentByOrderQuery;
import com.ecommerce.shipping.application.query.GetShipmentByOrderQueryHandler;
import com.ecommerce.shipping.domain.exception.InvalidShipmentStateException;
import com.ecommerce.shipping.domain.exception.ShipmentNotFoundException;
import com.ecommerce.shipping.domain.model.ShipmentStatus;
import com.ecommerce.shipping.infrastructure.config.SecurityConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ShippingQueryController.class, ShippingCommandController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class ShippingControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private GetShipmentByOrderQueryHandler getShipmentByOrderQueryHandler;

    @MockitoBean
    private UpdateShipmentStatusCommandHandler updateShipmentStatusCommandHandler;

    @Test
    void getShipmentByOrderRequiresAuthAndEnforcesOwnershipOrAdmin() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID shipmentId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/shipments/orders/{orderId}", orderId))
                .andExpect(status().isUnauthorized());

        ShipmentResponse response = new ShipmentResponse(
                shipmentId,
                orderId,
                ownerId,
                "FASTSHIP",
                "TRK-WEB123",
                ShipmentStatus.IN_TRANSIT,
                "{\"city\":\"Seattle\"}",
                Instant.now(),
                null,
                Instant.now(),
                Instant.now(),
                List.of(new ShipmentEventResponse(
                        UUID.randomUUID(),
                        ShipmentStatus.IN_TRANSIT,
                        "Seattle Hub",
                        "Departed hub",
                        Instant.now()
                ))
        );
        when(getShipmentByOrderQueryHandler.handle(any())).thenReturn(response);

        mockMvc.perform(get("/api/v1/shipments/orders/{orderId}", orderId)
                        .with(jwt().jwt(j -> j.subject(ownerId.toString()).claim("roles", List.of("ROLE_CUSTOMER")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.data.trackingNumber").value("TRK-WEB123"))
                .andExpect(jsonPath("$.data.status").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.data.events[0].location").value("Seattle Hub"));

        mockMvc.perform(get("/api/v1/shipments/orders/{orderId}", orderId)
                        .with(jwt().jwt(j -> j.subject(otherUserId.toString()).claim("roles", List.of("ROLE_ADMIN")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(shipmentId.toString()));

        ArgumentCaptor<GetShipmentByOrderQuery> queryCaptor = ArgumentCaptor.forClass(GetShipmentByOrderQuery.class);
        verify(getShipmentByOrderQueryHandler, org.mockito.Mockito.times(2)).handle(queryCaptor.capture());
        assertThat(queryCaptor.getAllValues().get(0).admin()).isFalse();
        assertThat(queryCaptor.getAllValues().get(1).admin()).isTrue();

        doThrow(new ForbiddenException("SHIPMENT_ACCESS_DENIED", "Forbidden"))
                .when(getShipmentByOrderQueryHandler).handle(any());
        mockMvc.perform(get("/api/v1/shipments/orders/{orderId}", orderId)
                        .with(jwt().jwt(j -> j.subject(otherUserId.toString()).claim("roles", List.of("ROLE_CUSTOMER")))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("SHIPMENT_ACCESS_DENIED"));

        doThrow(ShipmentNotFoundException.forOrder(orderId))
                .when(getShipmentByOrderQueryHandler).handle(any());
        mockMvc.perform(get("/api/v1/shipments/orders/{orderId}", orderId)
                        .with(jwt().jwt(j -> j.subject(ownerId.toString()).claim("roles", List.of("ROLE_CUSTOMER")))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("SHIPMENT_NOT_FOUND"));
    }

    @Test
    void updateShipmentStatusEnforcesAdminOrSellerRoleAndMapsDomainErrors() throws Exception {
        UUID shipmentId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UpdateShipmentStatusRequest request = new UpdateShipmentStatusRequest(
                ShipmentStatus.IN_TRANSIT,
                "Chicago Hub",
                "In transit"
        );

        mockMvc.perform(patch("/api/v1/admin/shipments/{shipmentId}/status", shipmentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/v1/admin/shipments/{shipmentId}/status", shipmentId)
                        .with(jwt()
                                .jwt(j -> j.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        ShipmentResponse updated = new ShipmentResponse(
                shipmentId,
                orderId,
                userId,
                "FASTSHIP",
                "TRK-ADMIN1",
                ShipmentStatus.IN_TRANSIT,
                "{}",
                Instant.now(),
                null,
                Instant.now(),
                Instant.now(),
                List.of()
        );
        when(updateShipmentStatusCommandHandler.handle(any())).thenReturn(updated);

        mockMvc.perform(patch("/api/v1/admin/shipments/{shipmentId}/status", shipmentId)
                        .with(jwt()
                                .jwt(j -> j.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_SELLER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("IN_TRANSIT"));

        mockMvc.perform(patch("/api/v1/admin/shipments/{shipmentId}/status", shipmentId)
                        .with(jwt()
                                .jwt(j -> j.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackingNumber").value("TRK-ADMIN1"));

        when(updateShipmentStatusCommandHandler.handle(any()))
                .thenThrow(new InvalidShipmentStateException("Invalid transition"));
        mockMvc.perform(patch("/api/v1/admin/shipments/{shipmentId}/status", shipmentId)
                        .with(jwt()
                                .jwt(j -> j.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("INVALID_SHIPMENT_STATE"));

        mockMvc.perform(patch("/api/v1/admin/shipments/{shipmentId}/status", shipmentId)
                        .with(jwt()
                                .jwt(j -> j.subject(userId.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\":\"Hub\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
