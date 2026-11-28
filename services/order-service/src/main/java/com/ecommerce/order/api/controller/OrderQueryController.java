package com.ecommerce.order.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.api.PageResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.order.api.dto.OrderDetailResponse;
import com.ecommerce.order.api.dto.OrderSummaryResponse;
import com.ecommerce.order.application.query.GetOrderDetailQuery;
import com.ecommerce.order.application.query.GetOrderDetailQueryHandler;
import com.ecommerce.order.application.query.ListUserOrdersQuery;
import com.ecommerce.order.application.query.ListUserOrdersQueryHandler;
import com.ecommerce.order.domain.model.OrderStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Query controller for authenticated customer order history and details.
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Order Queries", description = "Read-side endpoints for user order history and order details")
public class OrderQueryController {

    private final ListUserOrdersQueryHandler listUserOrdersQueryHandler;
    private final GetOrderDetailQueryHandler getOrderDetailQueryHandler;

    public OrderQueryController(
            ListUserOrdersQueryHandler listUserOrdersQueryHandler,
            GetOrderDetailQueryHandler getOrderDetailQueryHandler
    ) {
        this.listUserOrdersQueryHandler = listUserOrdersQueryHandler;
        this.getOrderDetailQueryHandler = getOrderDetailQueryHandler;
    }

    @GetMapping
    @Operation(summary = "List user orders", description = "Returns paginated order summaries from order_summary_view")
    public ResponseEntity<ApiResponse<PageResponse<OrderSummaryResponse>>> listUserOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        PageResponse<OrderSummaryResponse> result = listUserOrdersQueryHandler.handle(
                new ListUserOrdersQuery(user.userId(), status, page, size)
        );
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Get order detail", description = "Returns full order details with ownership verification")
    public ResponseEntity<ApiResponse<OrderDetailResponse>> getOrderDetail(
            @PathVariable UUID orderId,
            Authentication authentication
    ) {
        SecurityUser user = SecurityUserExtractor.from(authentication);
        OrderDetailResponse detail = getOrderDetailQueryHandler.handle(
                new GetOrderDetailQuery(orderId, user.userId(), user.hasRole("ROLE_ADMIN"))
        );
        return ResponseEntity.ok(ApiResponse.ok(detail));
    }
}
