package com.ecommerce.user.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.user.api.dto.AddressResponse;
import com.ecommerce.user.api.dto.UserProfileResponse;
import com.ecommerce.user.application.query.GetMyProfileQuery;
import com.ecommerce.user.application.query.GetMyProfileQueryHandler;
import com.ecommerce.user.application.query.ListMyAddressesQuery;
import com.ecommerce.user.application.query.ListMyAddressesQueryHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CQRS Query controller for reading the authenticated customer's profile and addresses.
 */
@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "User Profile Queries", description = "Read-side endpoints for customer profile and address book")
public class UserProfileQueryController {

    private final GetMyProfileQueryHandler getMyProfileQueryHandler;
    private final ListMyAddressesQueryHandler listMyAddressesQueryHandler;

    public UserProfileQueryController(
            GetMyProfileQueryHandler getMyProfileQueryHandler,
            ListMyAddressesQueryHandler listMyAddressesQueryHandler
    ) {
        this.getMyProfileQueryHandler = getMyProfileQueryHandler;
        this.listMyAddressesQueryHandler = listMyAddressesQueryHandler;
    }

    @GetMapping
    @Operation(summary = "Get my profile", description = "Returns the authenticated customer's profile projection")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getMyProfile(Authentication authentication) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        UserProfileResponse response = getMyProfileQueryHandler.handle(new GetMyProfileQuery(user.userId()));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @GetMapping("/addresses")
    @Operation(summary = "List my addresses", description = "Returns all addresses belonging to the authenticated customer")
    public ResponseEntity<ApiResponse<List<AddressResponse>>> listMyAddresses(Authentication authentication) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        List<AddressResponse> response = listMyAddressesQueryHandler.handle(new ListMyAddressesQuery(user.userId()));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
