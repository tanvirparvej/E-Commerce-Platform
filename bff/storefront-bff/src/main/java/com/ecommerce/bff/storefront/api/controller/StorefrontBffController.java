package com.ecommerce.bff.storefront.api.controller;

import com.ecommerce.bff.storefront.api.dto.CheckoutSummaryResponse;
import com.ecommerce.bff.storefront.api.dto.OrderDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.ProductDetailBffResponse;
import com.ecommerce.bff.storefront.api.dto.StorefrontHomeResponse;
import com.ecommerce.bff.storefront.application.StorefrontAggregationService;
import com.ecommerce.bff.storefront.infrastructure.context.BffRequestContext;
import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUserExtractor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Screen-oriented aggregation endpoints for the Angular Storefront.
 */
@RestController
@RequestMapping("/api/v1/bff/storefront")
@Tag(name = "Storefront BFF", description = "Parallel screen-oriented aggregation endpoints for storefront UI")
public class StorefrontBffController {

    private final StorefrontAggregationService aggregationService;

    public StorefrontBffController(StorefrontAggregationService aggregationService) {
        this.aggregationService = aggregationService;
    }

    @GetMapping("/home")
    @Operation(summary = "Get storefront home view", description = "Aggregates category tree, featured products, and optional cart count in parallel")
    public ResponseEntity<ApiResponse<StorefrontHomeResponse>> getHome(
            @RequestParam(defaultValue = "12") int featuredSize,
            @RequestHeader(value = BffRequestContext.GUEST_TOKEN_HEADER, required = false) String guestToken,
            Authentication authentication
    ) {
        boolean hasIdentity = isJwtAuthenticated(authentication)
                || (guestToken != null && !guestToken.isBlank());
        return ResponseEntity.ok(ApiResponse.ok(aggregationService.getHome(hasIdentity, featuredSize)));
    }

    @GetMapping("/products/{slug}")
    @Operation(summary = "Get storefront product detail", description = "Aggregates catalog product detail with live inventory availability per variant SKU")
    public ResponseEntity<ApiResponse<ProductDetailBffResponse>> getProductDetail(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(aggregationService.getProductDetail(slug)));
    }

    @GetMapping("/checkout-summary")
    @Operation(summary = "Get checkout summary", description = "Aggregates cart, saved addresses, and live inventory stock warnings for authenticated checkout")
    public ResponseEntity<ApiResponse<CheckoutSummaryResponse>> getCheckoutSummary(Authentication authentication) {
        SecurityUserExtractor.from(authentication);
        return ResponseEntity.ok(ApiResponse.ok(aggregationService.getCheckoutSummary()));
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Get storefront order tracking detail", description = "Aggregates order detail with optional payment and shipping status in parallel")
    public ResponseEntity<ApiResponse<OrderDetailBffResponse>> getOrderDetail(
            @PathVariable UUID orderId,
            Authentication authentication
    ) {
        SecurityUserExtractor.from(authentication);
        return ResponseEntity.ok(ApiResponse.ok(aggregationService.getOrderDetail(orderId)));
    }

    private static boolean isJwtAuthenticated(Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken
                || (authentication != null && authentication.getPrincipal() instanceof Jwt);
    }
}
