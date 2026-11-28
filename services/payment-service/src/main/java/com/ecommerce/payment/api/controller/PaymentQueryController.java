package com.ecommerce.payment.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.security.SecurityUser;
import com.ecommerce.common.security.SecurityUserExtractor;
import com.ecommerce.payment.api.dto.PaymentResponse;
import com.ecommerce.payment.application.query.GetPaymentByOrderQuery;
import com.ecommerce.payment.application.query.GetPaymentByOrderQueryHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * CQRS Query controller exposing read-only payment details for orders.
 */
@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payment Queries", description = "Read-side payment status and ledger query endpoints")
public class PaymentQueryController {

    private final GetPaymentByOrderQueryHandler getPaymentByOrderQueryHandler;

    public PaymentQueryController(GetPaymentByOrderQueryHandler getPaymentByOrderQueryHandler) {
        this.getPaymentByOrderQueryHandler = getPaymentByOrderQueryHandler;
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Get payment by order ID", description = "Returns payment details and double-entry ledger for the order owner or an admin")
    public ResponseEntity<ApiResponse<PaymentResponse>> getPaymentByOrderId(
            @PathVariable UUID orderId,
            Authentication authentication
    ) {
        SecurityUser requester = SecurityUserExtractor.from(authentication);
        PaymentResponse response = getPaymentByOrderQueryHandler.handle(new GetPaymentByOrderQuery(orderId, requester));
        return ResponseEntity.ok(ApiResponse.ok(response));
    }
}
