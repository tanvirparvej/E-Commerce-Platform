package com.ecommerce.common.api;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import org.slf4j.MDC;

import java.time.Instant;

/**
 * Standard API response envelope for non-error responses.
 */
public record ApiResponse<T>(
        boolean success,
        T data,
        Instant timestamp,
        String correlationId
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, Instant.now(), MDC.get(CorrelationIdConstants.MDC_KEY));
    }

    public static <T> ApiResponse<T> ok(T data, String correlationId) {
        return new ApiResponse<>(true, data, Instant.now(), correlationId);
    }
}
