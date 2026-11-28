package com.ecommerce.shipping.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.shipping.api.dto.ShipmentResponse;
import com.ecommerce.shipping.api.dto.UpdateShipmentStatusRequest;
import com.ecommerce.shipping.application.command.UpdateShipmentStatusCommand;
import com.ecommerce.shipping.application.command.UpdateShipmentStatusCommandHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Command controller for administrative/carrier shipment status updates.
 */
@RestController
@RequestMapping("/api/v1/admin/shipments")
@Tag(name = "Shipping Admin Commands", description = "Write-side endpoints for advancing shipment carrier status")
public class ShippingCommandController {

    private final UpdateShipmentStatusCommandHandler updateShipmentStatusCommandHandler;

    public ShippingCommandController(UpdateShipmentStatusCommandHandler updateShipmentStatusCommandHandler) {
        this.updateShipmentStatusCommandHandler = updateShipmentStatusCommandHandler;
    }

    @PatchMapping("/{shipmentId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
    @Operation(summary = "Update shipment status", description = "Advances shipment through LABEL_CREATED -> IN_TRANSIT -> OUT_FOR_DELIVERY -> DELIVERED")
    public ResponseEntity<ApiResponse<ShipmentResponse>> updateShipmentStatus(
            @PathVariable UUID shipmentId,
            @Valid @RequestBody UpdateShipmentStatusRequest request
    ) {
        ShipmentResponse response = updateShipmentStatusCommandHandler.handle(
                new UpdateShipmentStatusCommand(
                        shipmentId,
                        request.status(),
                        request.location(),
                        request.description(),
                        MDC.get(CorrelationIdConstants.MDC_KEY)
                )
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
