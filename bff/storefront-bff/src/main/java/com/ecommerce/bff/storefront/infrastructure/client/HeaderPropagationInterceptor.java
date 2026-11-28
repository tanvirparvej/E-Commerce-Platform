package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.infrastructure.context.BffRequestContext;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/**
 * Propagates Authorization, X-Guest-Token, and X-Correlation-ID (from MDC) to outgoing RestClient calls.
 */
public class HeaderPropagationInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request,
            byte[] body,
            ClientHttpRequestExecution execution
    ) throws IOException {
        String correlationId = MDC.get(CorrelationIdConstants.MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            request.getHeaders().set(CorrelationIdConstants.HEADER_NAME, correlationId.trim());
        }

        String authorization = BffRequestContext.currentAuthorization();
        if (authorization != null) {
            request.getHeaders().set(HttpHeaders.AUTHORIZATION, authorization);
        }

        String guestToken = BffRequestContext.currentGuestToken();
        if (guestToken != null) {
            request.getHeaders().set(BffRequestContext.GUEST_TOKEN_HEADER, guestToken);
        }

        return execution.execute(request, body);
    }
}
