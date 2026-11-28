package com.ecommerce.inventory.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.inventory.api.dto.BatchInventoryRequest;
import com.ecommerce.inventory.api.dto.InventoryAvailabilityResponse;
import com.ecommerce.inventory.application.query.GetBatchSkuAvailabilityQuery;
import com.ecommerce.inventory.application.query.GetBatchSkuAvailabilityQueryHandler;
import com.ecommerce.inventory.application.query.GetSkuAvailabilityQuery;
import com.ecommerce.inventory.application.query.GetSkuAvailabilityQueryHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-side REST controller for public and internal SKU availability checks.
 */
@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Inventory Queries", description = "Public and BFF stock availability lookups")
public class InventoryQueryController {

    private final GetSkuAvailabilityQueryHandler getSkuAvailabilityQueryHandler;
    private final GetBatchSkuAvailabilityQueryHandler getBatchSkuAvailabilityQueryHandler;

    public InventoryQueryController(
            GetSkuAvailabilityQueryHandler getSkuAvailabilityQueryHandler,
            GetBatchSkuAvailabilityQueryHandler getBatchSkuAvailabilityQueryHandler
    ) {
        this.getSkuAvailabilityQueryHandler = getSkuAvailabilityQueryHandler;
        this.getBatchSkuAvailabilityQueryHandler = getBatchSkuAvailabilityQueryHandler;
    }

    @GetMapping("/skus/{sku}")
    @Operation(summary = "Get stock availability for a single SKU")
    public ResponseEntity<ApiResponse<InventoryAvailabilityResponse>> getSkuAvailability(@PathVariable String sku) {
        InventoryAvailabilityResponse response = getSkuAvailabilityQueryHandler.handle(new GetSkuAvailabilityQuery(sku));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PostMapping("/skus/batch")
    @Operation(summary = "Batch lookup stock availability for multiple SKUs")
    public ResponseEntity<ApiResponse<List<InventoryAvailabilityResponse>>> getBatchSkuAvailability(
            @Valid @RequestBody BatchInventoryRequest request
    ) {
        List<InventoryAvailabilityResponse> responses =
                getBatchSkuAvailabilityQueryHandler.handle(new GetBatchSkuAvailabilityQuery(request.skus()));
        return ResponseEntity.ok(ApiResponse.ok(responses));
    }
}
