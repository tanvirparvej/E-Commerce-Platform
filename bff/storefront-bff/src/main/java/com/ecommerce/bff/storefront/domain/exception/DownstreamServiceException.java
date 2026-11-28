package com.ecommerce.bff.storefront.domain.exception;

import com.ecommerce.common.exception.DomainException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when a required downstream microservice fails or is unreachable (HTTP 503).
 */
public class DownstreamServiceException extends DomainException {

    public DownstreamServiceException(String serviceName, String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "DOWNSTREAM_SERVICE_UNAVAILABLE",
                serviceName + " is unavailable: " + message);
    }
}
