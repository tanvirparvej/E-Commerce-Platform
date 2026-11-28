package com.ecommerce.shipping.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.application.query.GetShipmentByOrderQuery;
import com.ecommerce.shipping.application.query.GetShipmentByOrderQueryHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Query controller exposing customer and admin shipment tracking endpoints.
 */
@RestController
@RequestMapping("/api/v1/shipments")
@Tag(name = "Shipping Queries", description = "Read-side shipment tracking endpoints")
public class ShippingQueryController {

    private final GetShipmentByOrderQueryHandler getShipmentByOrderQueryHandler;

    public ShippingQueryController(GetShipmentByOrderQueryHandler getShipmentByOrderQueryHandler) {
        this.getShipmentByOrderQueryHandler = getShipmentByOrderQueryHandler;
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Get shipment by order ID", description = "Returns shipment status and milestone events for the order owner or an administrator")
    public ResponseEntity<ApiResponse<ShipmentResponse>> getShipmentByOrderId(
            @PathVariable UUID orderId,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        ShipmentResponse response = getShipmentByOrderQueryHandler.handle(
                new GetShipmentByOrderQuery(orderId, user.userId(), user.hasRole("ROLE_ADMIN"))
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
