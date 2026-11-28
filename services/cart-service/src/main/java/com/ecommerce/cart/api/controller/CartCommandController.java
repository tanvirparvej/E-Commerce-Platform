package com.ecommerce.cart.api.controller;

import com.ecommerce.cart.api.dto.AddCartItemRequest;
import com.ecommerce.cart.api.dto.CartResponse;
import com.ecommerce.cart.api.dto.UpdateCartItemRequest;
import com.ecommerce.cart.application.command.AddCartItemCommand;
import com.ecommerce.cart.application.command.AddCartItemCommandHandler;
import com.ecommerce.cart.application.command.ClearCartCommand;
import com.ecommerce.cart.application.command.ClearCartCommandHandler;
import com.ecommerce.cart.application.command.MergeCartCommand;
import com.ecommerce.cart.application.command.MergeCartCommandHandler;
import com.ecommerce.cart.application.command.RemoveCartItemCommand;
import com.ecommerce.cart.application.command.RemoveCartItemCommandHandler;
import com.ecommerce.cart.application.command.UpdateCartItemCommand;
import com.ecommerce.cart.application.command.UpdateCartItemCommandHandler;
import com.ecommerce.cart.domain.exception.InvalidCartRequestException;
import com.ecommerce.cart.domain.model.CartOwner;
import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CQRS Command controller for modifying and merging user or guest shopping carts.
 */
@RestController
@RequestMapping("/api/v1/cart")
@Tag(name = "Cart Commands", description = "Write-side endpoints for modifying and merging shopping carts")
public class CartCommandController {

    private final AddCartItemCommandHandler addCartItemCommandHandler;
    private final UpdateCartItemCommandHandler updateCartItemCommandHandler;
    private final RemoveCartItemCommandHandler removeCartItemCommandHandler;
    private final ClearCartCommandHandler clearCartCommandHandler;
    private final MergeCartCommandHandler mergeCartCommandHandler;

    public CartCommandController(
            AddCartItemCommandHandler addCartItemCommandHandler,
            UpdateCartItemCommandHandler updateCartItemCommandHandler,
            RemoveCartItemCommandHandler removeCartItemCommandHandler,
            ClearCartCommandHandler clearCartCommandHandler,
            MergeCartCommandHandler mergeCartCommandHandler
    ) {
        this.addCartItemCommandHandler = addCartItemCommandHandler;
        this.updateCartItemCommandHandler = updateCartItemCommandHandler;
        this.removeCartItemCommandHandler = removeCartItemCommandHandler;
        this.clearCartCommandHandler = clearCartCommandHandler;
        this.mergeCartCommandHandler = mergeCartCommandHandler;
    }

    @PostMapping("/items")
    @Operation(summary = "Add item to cart", description = "Adds a SKU or increments its quantity after validating with catalog-service")
    public ResponseEntity<ApiResponse<CartResponse>> addItem(
            @RequestHeader(value = CartOwnerResolver.GUEST_TOKEN_HEADER, required = false) String guestToken,
            @Valid @RequestBody AddCartItemRequest request,
            Authentication authentication
    ) {
        CartOwner owner = CartOwnerResolver.resolve(authentication, guestToken);
        CartResponse response = addCartItemCommandHandler.handle(
                new AddCartItemCommand(owner, request.sku(), request.quantity())
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PutMapping("/items/{sku}")
    @Operation(summary = "Update cart item quantity", description = "Sets the quantity of an existing cart SKU and refreshes catalog metadata")
    public ResponseEntity<ApiResponse<CartResponse>> updateItem(
            @PathVariable String sku,
            @RequestHeader(value = CartOwnerResolver.GUEST_TOKEN_HEADER, required = false) String guestToken,
            @Valid @RequestBody UpdateCartItemRequest request,
            Authentication authentication
    ) {
        CartOwner owner = CartOwnerResolver.resolve(authentication, guestToken);
        CartResponse response = updateCartItemCommandHandler.handle(
                new UpdateCartItemCommand(owner, sku, request.quantity())
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping("/items/{sku}")
    @Operation(summary = "Remove cart item", description = "Removes a single SKU from the user's or guest's cart")
    public ResponseEntity<ApiResponse<CartResponse>> removeItem(
            @PathVariable String sku,
            @RequestHeader(value = CartOwnerResolver.GUEST_TOKEN_HEADER, required = false) String guestToken,
            Authentication authentication
    ) {
        CartOwner owner = CartOwnerResolver.resolve(authentication, guestToken);
        CartResponse response = removeCartItemCommandHandler.handle(
                new RemoveCartItemCommand(owner, sku)
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @DeleteMapping
    @Operation(summary = "Clear cart", description = "Removes all items from the user's or guest's cart")
    public ResponseEntity<ApiResponse<CartResponse>> clearCart(
            @RequestHeader(value = CartOwnerResolver.GUEST_TOKEN_HEADER, required = false) String guestToken,
            Authentication authentication
    ) {
        CartOwner owner = CartOwnerResolver.resolve(authentication, guestToken);
        CartResponse response = clearCartCommandHandler.handle(new ClearCartCommand(owner));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @PostMapping("/merge")
    @Operation(summary = "Merge guest cart", description = "Merges an anonymous guest cart into the authenticated user's cart")
    public ResponseEntity<ApiResponse<CartResponse>> mergeCart(
            @RequestHeader(value = CartOwnerResolver.GUEST_TOKEN_HEADER, required = false) String guestToken,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        if (guestToken == null || guestToken.isBlank()) {
            throw new InvalidCartRequestException(
                    "MISSING_GUEST_TOKEN",
                    "X-Guest-Token header is required to merge guest cart"
            );
        }
        CartResponse response = mergeCartCommandHandler.handle(
                new MergeCartCommand(user.userId(), guestToken.trim())
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
