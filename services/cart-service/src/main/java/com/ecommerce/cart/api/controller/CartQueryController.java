package com.ecommerce.cart.api.controller;

import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.application.query.GetCartQuery;
import com.ecommerce.cart.application.query.GetCartQueryHandler;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CQRS Query controller for reading user and guest shopping carts.
 */
@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "Cart Queries", description = "Read-side endpoint for retrieving shopping carts")
public class CartQueryController {

    private final GetCartQueryHandler getCartQueryHandler;

    public CartQueryController(GetCartQueryHandler getCartQueryHandler) {
        this.getCartQueryHandler = getCartQueryHandler;
    }

    @GetMapping
    @Operation(summary = "Get cart", description = "Retrieves the current cart for an authenticated user or guest token")
    public ResponseEntity<ApiResponse<CartResponse>> getCart(
            @RequestHeader(value = CartOwnerResolver.GUEST_TOKEN_HEADER, required = false) String guestToken,
            Authentication authentication
    ) {
        CartOwner owner = CartOwnerResolver.resolve(authentication, guestToken);
        CartResponse response = getCartQueryHandler.handle(new GetCartQuery(owner));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
