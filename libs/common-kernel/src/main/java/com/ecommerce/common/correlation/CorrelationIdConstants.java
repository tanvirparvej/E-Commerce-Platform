package com.ecommerce.common.correlation;

import org.slf4j.MDC;

import java.util.UUID;

/**
 * Constants and helpers for cross-service X-Correlation-ID propagation.
 */
public final class CorrelationIdConstants {

    public static final String HEADER_NAME = "X-Correlation-ID";
    public static final String MDC_KEY = "correlationId";

    private CorrelationIdConstants() {
    }

    public static String getOrGenerate(String candidate) {
        if (candidate != null && !candidate.isBlank()) {
            return candidate.trim();
        }
        String existing = MDC.get(MDC_KEY);
        return (existing != null && !existing.isBlank()) ? existing : UUID.randomUUID().toString();
    }

    public static String currentOrGenerate() {
        return getOrGenerate(null);
    }
}
