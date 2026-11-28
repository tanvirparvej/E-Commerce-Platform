package com.ecommerce.user.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.user.api.dto.AddressRequest;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.api.dto.UpdateProfileRequest;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.application.command.AddAddressCommand;
import com.ecommerce.user.application.command.AddAddressCommandHandler;
import com.ecommerce.user.application.command.DeleteAddressCommand;
import com.ecommerce.user.application.command.DeleteAddressCommandHandler;
import com.ecommerce.user.application.command.UpdateAddressCommand;
import com.ecommerce.user.application.command.UpdateAddressCommandHandler;
import com.ecommerce.user.application.command.UpdateProfileCommand;
import com.ecommerce.user.application.command.UpdateProfileCommandHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Command controller for updating customer profiles and managing address book entries.
 */
@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "User Profile Commands", description = "Write-side endpoints for customer profile and address management")
public class UserProfileCommandController {

    private final UpdateProfileCommandHandler updateProfileCommandHandler;
    private final AddAddressCommandHandler addAddressCommandHandler;
    private final UpdateAddressCommandHandler updateAddressCommandHandler;
    private final DeleteAddressCommandHandler deleteAddressCommandHandler;

    public UserProfileCommandController(
            UpdateProfileCommandHandler updateProfileCommandHandler,
            AddAddressCommandHandler addAddressCommandHandler,
            UpdateAddressCommandHandler updateAddressCommandHandler,
            DeleteAddressCommandHandler deleteAddressCommandHandler
    ) {
        this.updateProfileCommandHandler = updateProfileCommandHandler;
        this.addAddressCommandHandler = addAddressCommandHandler;
        this.updateAddressCommandHandler = updateAddressCommandHandler;
        this.deleteAddressCommandHandler = deleteAddressCommandHandler;
    }

    @PutMapping
    @Operation(summary = "Update my profile", description = "Updates the authenticated customer's profile details")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateMyProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        UserProfileResponse response = updateProfileCommandHandler.handle(new UpdateProfileCommand(
                user.userId(),
                request.firstName(),
                request.lastName(),
                request.phone(),
                request.avatarUrl()
        ));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PostMapping("/addresses")
    @Operation(summary = "Add address", description = "Adds a new address to the authenticated customer's address book")
    public ResponseEntity<ApiResponse<AddressResponse>> addAddress(
            @Valid @RequestBody AddressRequest request,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        AddressResponse response = addAddressCommandHandler.handle(new AddAddressCommand(
                user.userId(),
                request.label(),
                request.recipientName(),
                request.line1(),
                request.line2(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.country(),
                request.isDefault()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @PutMapping("/addresses/{id}")
    @Operation(summary = "Update address", description = "Updates an existing address owned by the authenticated customer")
    public ResponseEntity<ApiResponse<AddressResponse>> updateAddress(
            @PathVariable UUID id,
            @Valid @RequestBody AddressRequest request,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        AddressResponse response = updateAddressCommandHandler.handle(new UpdateAddressCommand(
                user.userId(),
                id,
                request.label(),
                request.recipientName(),
                request.line1(),
                request.line2(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.country(),
                request.isDefault()
        ));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/addresses/{id}")
    @Operation(summary = "Delete address", description = "Deletes an address owned by the authenticated customer")
    public ResponseEntity<ApiResponse<Void>> deleteAddress(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        deleteAddressCommandHandler.handle(new DeleteAddressCommand(user.userId(), id));
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
