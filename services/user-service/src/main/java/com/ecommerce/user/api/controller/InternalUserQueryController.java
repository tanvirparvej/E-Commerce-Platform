package com.ecommerce.user.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.application.query.GetInternalUserAddressQuery;
import com.ecommerce.user.application.query.GetInternalUserAddressQueryHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Internal CQRS Query controller exposing validated customer address snapshots to peer microservices.
 */
@RestController
@RequestMapping("/api/v1/internal/users")
@Tag(name = "Internal User Queries", description = "Internal endpoints for retrieving validated customer address snapshots")
public class InternalUserQueryController {

    private final GetInternalUserAddressQueryHandler getInternalUserAddressQueryHandler;

    public InternalUserQueryController(GetInternalUserAddressQueryHandler getInternalUserAddressQueryHandler) {
        this.getInternalUserAddressQueryHandler = getInternalUserAddressQueryHandler;
    }

    @GetMapping("/{userId}/addresses/{addressId}")
    @Operation(summary = "Get internal user address", description = "Returns an address snapshot after verifying ownership by the specified user")
    public ResponseEntity<ApiResponse<AddressResponse>> getUserAddress(
            @PathVariable UUID userId,
            @PathVariable UUID addressId
    ) {
        AddressResponse response = getInternalUserAddressQueryHandler.handle(
                new GetInternalUserAddressQuery(userId, addressId)
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
