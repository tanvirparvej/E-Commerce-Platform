package com.ecommerce.order.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when POST /api/v1/orders is called without a valid Idempotency-Key header.
 */
public class MissingIdempotencyKeyException extends DomainException {

    public MissingIdempotencyKeyException() {
        super(HttpStatus.BAD_REQUEST, "MISSING_IDEMPOTENCY_KEY", "Idempotency-Key header is required");
    }
}
