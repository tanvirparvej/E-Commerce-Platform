package com.ecommerce.order.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.order.api.dto.CancelOrderRequest;
import com.ecommerce.order.api.dto.CreateOrderRequest;
import com.ecommerce.order.api.dto.OrderResponse;
import com.ecommerce.order.application.command.CancelOrderCommand;
import com.ecommerce.order.application.command.CancelOrderCommandHandler;
import com.ecommerce.order.application.command.CreateOrderCommand;
import com.ecommerce.order.application.command.CreateOrderCommandHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Command controller for creating and cancelling orders.
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Order Commands", description = "Write-side endpoints for creating and cancelling orders")
public class OrderCommandController {

    private final CreateOrderCommandHandler createOrderCommandHandler;
    private final CancelOrderCommandHandler cancelOrderCommandHandler;

    public OrderCommandController(
            CreateOrderCommandHandler createOrderCommandHandler,
            CancelOrderCommandHandler cancelOrderCommandHandler
    ) {
        this.createOrderCommandHandler = createOrderCommandHandler;
        this.cancelOrderCommandHandler = cancelOrderCommandHandler;
    }

    @PostMapping
    @Operation(summary = "Create an order", description = "Creates a PENDING order with server-side catalog pricing and kicks off the checkout Saga")
    public ResponseEntity<ApiResponse<OrderResponse>> createOrder(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        OrderResponse response = createOrderCommandHandler.handle(
                new CreateOrderCommand(user.userId(), idempotencyKey, request)
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.ok(response));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Cancel an order", description = "Cancels an order if not yet shipped and triggers Saga compensation")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @PathVariable UUID orderId,
            @RequestBody(required = false) CancelOrderRequest request,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        String reason = request != null ? request.reason() : null;
        OrderResponse response = cancelOrderCommandHandler.handle(
                new CancelOrderCommand(orderId, user.userId(), user.hasRole("ROLE_ADMIN"), reason)
        );
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
