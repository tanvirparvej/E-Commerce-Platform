package com.ecommerce.payment.api.controller;

import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.ecommerce.payment.api.dto.WebhookAckResponse;
import com.ecommerce.payment.application.command.ProcessWebhookCommand;
import com.ecommerce.payment.application.command.ProcessWebhookCommandHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CQRS Command controller receiving and verifying payment provider webhooks.
 */
@RestController
@RequestMapping("/api/v1/payments/webhooks")
@Tag(name = "Payment Webhooks", description = "HMAC-SHA256 verified inbound payment provider webhook endpoints")
public class PaymentWebhookController {

    private final ProcessWebhookCommandHandler processWebhookCommandHandler;

    public PaymentWebhookController(ProcessWebhookCommandHandler processWebhookCommandHandler) {
        this.processWebhookCommandHandler = processWebhookCommandHandler;
    }

    @PostMapping("/{provider}")
    @Operation(summary = "Handle provider webhook", description = "Verifies X-Webhook-Signature HMAC-SHA256 header and processes webhook idempotently")
    public ResponseEntity<ApiResponse<WebhookAckResponse>> handleWebhook(
            @PathVariable String provider,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signatureHeader,
            @RequestBody String rawPayload
    ) {
        WebhookAckResponse ack = processWebhookCommandHandler.handle(new ProcessWebhookCommand(
                provider,
                signatureHeader,
                rawPayload,
                MDC.get(CorrelationIdConstants.MDC_KEY)
        ));
        return ResponseEntity.ok(ApiResponse.ok(ack));
    }
}
