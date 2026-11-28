package com.ecommerce.payment.api.controller;

import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.UnauthorizedException;
import com.ecommerce.common.web.GlobalExceptionHandler;
import com.ecommerce.payment.api.dto.PaymentLedgerEntryResponse;
import com.ecommerce.payment.api.dto.PaymentResponse;
import com.ecommerce.payment.api.dto.WebhookAckResponse;
import com.ecommerce.payment.application.command.ProcessWebhookCommand;
import com.ecommerce.payment.application.command.ProcessWebhookCommandHandler;
import com.ecommerce.payment.application.query.GetPaymentByOrderQuery;
import com.ecommerce.payment.application.query.GetPaymentByOrderQueryHandler;
import com.ecommerce.payment.domain.exception.PaymentNotFoundException;
import com.ecommerce.payment.domain.model.LedgerEntryType;
import com.ecommerce.payment.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {PaymentQueryController.class, PaymentWebhookController.class})
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class PaymentControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private GetPaymentByOrderQueryHandler getPaymentByOrderQueryHandler;

    @MockitoBean
    private ProcessWebhookCommandHandler processWebhookCommandHandler;

    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID OTHER_USER_ID = UUID.randomUUID();
    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @Test
    void getPaymentByOrderRequiresAuthAndEnforcesOwnershipOrAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/payments/orders/{orderId}", ORDER_ID))
                .andExpect(status().isUnauthorized());

        PaymentResponse paymentResponse = new PaymentResponse(
                PAYMENT_ID,
                ORDER_ID,
                OWNER_ID,
                5000L,
                "USD",
                "MOCK",
                "mock_tx_1",
                "SUCCEEDED",
                null,
                Instant.now(),
                Instant.now(),
                List.of(
                        new PaymentLedgerEntryResponse(UUID.randomUUID(), LedgerEntryType.DEBIT, "CUSTOMER_CLEARING", 5000L, "USD", "Charge", Instant.now()),
                        new PaymentLedgerEntryResponse(UUID.randomUUID(), LedgerEntryType.CREDIT, "MERCHANT_SETTLEMENT", 5000L, "USD", "Credit", Instant.now())
                )
        );

        when(getPaymentByOrderQueryHandler.handle(any(GetPaymentByOrderQuery.class)))
                .thenAnswer(inv -> {
                    GetPaymentByOrderQuery q = inv.getArgument(0);
                    if (!q.requester().hasRole("ROLE_ADMIN") && !q.requester().userId().equals(OWNER_ID)) {
                        throw new ForbiddenException("PAYMENT_ACCESS_DENIED", "Forbidden");
                    }
                    return paymentResponse;
                });

        mockMvc.perform(get("/api/v1/payments/orders/{orderId}", ORDER_ID)
                        .with(jwt()
                                .jwt(j -> j.subject(OTHER_USER_ID.toString()).claim("roles", List.of("ROLE_CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("PAYMENT_ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/payments/orders/{orderId}", ORDER_ID)
                        .with(jwt()
                                .jwt(j -> j.subject(OWNER_ID.toString()).claim("roles", List.of("ROLE_CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.orderId").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$.data.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.data.ledgerEntries.length()").value(2));

        mockMvc.perform(get("/api/v1/payments/orders/{orderId}", ORDER_ID)
                        .with(jwt()
                                .jwt(j -> j.subject(OTHER_USER_ID.toString()).claim("roles", List.of("ROLE_ADMIN")))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(PAYMENT_ID.toString()));

        when(getPaymentByOrderQueryHandler.handle(any(GetPaymentByOrderQuery.class)))
                .thenThrow(new PaymentNotFoundException(ORDER_ID));

        mockMvc.perform(get("/api/v1/payments/orders/{orderId}", ORDER_ID)
                        .with(jwt()
                                .jwt(j -> j.subject(OWNER_ID.toString()).claim("roles", List.of("ROLE_CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PAYMENT_NOT_FOUND"));
    }

    @Test
    void webhookEndpointIsPermittedWithoutJwtAndEnforcesHmacSignature() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(processWebhookCommandHandler.handle(any(ProcessWebhookCommand.class)))
                .thenAnswer(inv -> {
                    ProcessWebhookCommand cmd = inv.getArgument(0);
                    if (!"valid-sig".equals(cmd.signatureHeader())) {
                        throw new UnauthorizedException("INVALID_WEBHOOK_SIGNATURE", "Invalid signature");
                    }
                    return new WebhookAckResponse(cmd.provider(), eventId, "payment.succeeded", "PROCESSED");
                });

        mockMvc.perform(post("/api/v1/payments/webhooks/mock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Webhook-Signature", "bad-sig")
                        .content("{\"eventId\":\"" + eventId + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_WEBHOOK_SIGNATURE"));

        mockMvc.perform(post("/api/v1/payments/webhooks/mock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Webhook-Signature", "valid-sig")
                        .content("{\"eventId\":\"" + eventId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("mock"))
                .andExpect(jsonPath("$.data.status").value("PROCESSED"));
    }
}
