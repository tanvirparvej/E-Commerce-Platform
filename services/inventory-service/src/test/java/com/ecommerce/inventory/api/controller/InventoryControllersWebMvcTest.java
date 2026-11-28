package com.ecommerce.inventory.api.controller;

import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.inventory.api.dto.AdjustInventoryRequest;
import com.ecommerce.inventory.api.dto.BatchInventoryRequest;
import com.ecommerce.inventory.api.dto.InventoryAdjustmentResponse;
import com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse;
import com.ecommerce.inventory.application.command.AdjustStockCommandHandler;
import com.ecommerce.inventory.application.query.GetBatchSkuAvailabilityQueryHandler;
import com.ecommerce.inventory.application.query.GetSkuAvailabilityQueryHandler;
import com.ecommerce.inventory.domain.exception.InventoryNotFoundException;
import com.ecommerce.inventory.infrastructure.config.SecurityConfig;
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

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {InventoryQueryController.class, InventoryCommandController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class InventoryControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private GetSkuAvailabilityQueryHandler getSkuAvailabilityQueryHandler;

    @MockitoBean
    private GetBatchSkuAvailabilityQueryHandler getBatchSkuAvailabilityQueryHandler;

    @MockitoBean
    private AdjustStockCommandHandler adjustStockCommandHandler;

    private static final UUID USER_ID = UUID.randomUUID();

    @Test
    void getSkuAvailabilityIsPublicAndReturnsAvailabilityOr404() throws Exception {
        when(getSkuAvailabilityQueryHandler.handle(any()))
                .thenReturn(new InventoryAvailabilityResponse("SKU-1", "WH-1", 12, 2, true));

        mockMvc.perform(get("/api/v1/inventory/skus/SKU-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.sku").value("SKU-1"))
                .andExpect(jsonPath("$.data.availableQty").value(12))
                .andExpect(jsonPath("$.data.reservedQty").value(2))
                .andExpect(jsonPath("$.data.inStock").value(true));

        when(getSkuAvailabilityQueryHandler.handle(any()))
                .thenThrow(new InventoryNotFoundException("SKU-UNKNOWN"));

        mockMvc.perform(get("/api/v1/inventory/skus/SKU-UNKNOWN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("SKU_NOT_FOUND"));
    }

    @Test
    void batchSkuLookupIsPublicAndValidatesInput() throws Exception {
        when(getBatchSkuAvailabilityQueryHandler.handle(any()))
                .thenReturn(List.of(
                        new InventoryAvailabilityResponse("SKU-1", "WH-1", 5, 0, true),
                        new InventoryAvailabilityResponse("SKU-2", "WH-1", 0, 1, false)
                ));

        mockMvc.perform(post("/api/v1/inventory/skus/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new BatchInventoryRequest(List.of("SKU-1", "SKU-2")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].sku").value("SKU-1"))
                .andExpect(jsonPath("$.data[1].inStock").value(false));

        mockMvc.perform(post("/api/v1/inventory/skus/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skus\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adjustInventoryEnforcesAdminOrSellerRole() throws Exception {
        AdjustInventoryRequest request = new AdjustInventoryRequest("SKU-1", "WH-1", 10, "RESTOCK", "PO-1");

        mockMvc.perform(post("/api/v1/admin/inventory/adjust")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/admin/inventory/adjust")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        when(adjustStockCommandHandler.handle(any())).thenReturn(
                new InventoryAdjustmentResponse("SKU-1", "WH-1", 15, 0, true, 10, "RESTOCK", "PO-1")
        );

        mockMvc.perform(post("/api/v1/admin/inventory/adjust")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_SELLER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.availableQty").value(15));

        mockMvc.perform(post("/api/v1/admin/inventory/adjust")
                        .with(jwt()
                                .jwt(j -> j.subject(USER_ID.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sku").value("SKU-1"));
    }
}
