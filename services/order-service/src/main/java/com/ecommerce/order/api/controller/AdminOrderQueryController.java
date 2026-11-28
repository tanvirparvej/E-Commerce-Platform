package com.ecommerce.order.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.api.PageResponse;
import com.ecommerce.order.api.dto.OrderSummaryResponse;
import com.ecommerce.order.application.query.AdminListOrdersQuery;
import com.ecommerce.order.application.query.AdminListOrdersQueryHandler;
import com.ecommerce.order.domain.model.OrderStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * Admin CQRS Query controller for searching and filtering all platform orders.
 */
@RestController
@RequestMapping("/api/v1/admin/orders")
@Tag(name = "Admin Order Queries", description = "Admin dashboard endpoints for order management")
public class AdminOrderQueryController {

    private final AdminListOrdersQueryHandler adminListOrdersQueryHandler;

    public AdminOrderQueryController(AdminListOrdersQueryHandler adminListOrdersQueryHandler) {
        this.adminListOrdersQueryHandler = adminListOrdersQueryHandler;
    }

    @GetMapping
    @Operation(summary = "Admin list orders", description = "Returns paginated order summaries filtered by status and time range")
    public ResponseEntity<ApiResponse<PageResponse<OrderSummaryResponse>>> listOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageResponse<OrderSummaryResponse> result = adminListOrdersQueryHandler.handle(
                new AdminListOrdersQuery(status, from, to, page, size)
        );
        return ResponseEntity.ok(ApiResponse.ok(result));
    }
}
