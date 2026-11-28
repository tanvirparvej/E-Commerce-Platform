package com.ecommerce.inventory.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.inventory.api.dto.AdjustInventoryRequest;
import com.ecommerce.inventory.api.dto.InventoryAdjustmentResponse;
import com.ecommerce.inventory.application.command.AdjustStockCommand;
import com.ecommerce.inventory.application.command.AdjustStockCommandHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Write-side REST controller for admin and seller stock adjustments.
 */
@RestController
@RequestMapping("/api/v1/admin/inventory")
@Tag(name = "Inventory Commands", description = "Admin and seller stock management")
public class InventoryCommandController {

    private final AdjustStockCommandHandler adjustStockCommandHandler;

    public InventoryCommandController(AdjustStockCommandHandler adjustStockCommandHandler) {
        this.adjustStockCommandHandler = adjustStockCommandHandler;
    }

    @PostMapping("/adjust")
    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER')")
    @Operation(summary = "Adjust available stock quantity for a SKU")
    public ResponseEntity<ApiResponse<InventoryAdjustmentResponse>> adjustStock(
            @Valid @RequestBody AdjustInventoryRequest request
    ) {
        InventoryAdjustmentResponse response = adjustStockCommandHandler.handle(new AdjustStockCommand(
                request.sku(),
                request.warehouseCode(),
                request.delta(),
                request.reason(),
                request.referenceId()
        ));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
