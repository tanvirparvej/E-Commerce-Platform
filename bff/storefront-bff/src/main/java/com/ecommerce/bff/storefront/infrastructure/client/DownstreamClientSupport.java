package com.ecommerce.bff.storefront.infrastructure.client;

import com.ecommerce.bff.storefront.domain.exception.DownstreamServiceException;
import com.ecommerce.common.api.ApiResponse;
import com.ecommerce.common.exception.ForbiddenException;
import com.ecommerce.common.exception.ResourceNotFoundException;
import com.ecommerce.common.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Shared execution helper for required and optional downstream RestClient calls.
 */
public final class DownstreamClientSupport {

    private static final Logger log = LoggerFactory.getLogger(DownstreamClientSupport.class);

    private DownstreamClientSupport() {
    }

    public static <T> T executeRequired(
            String serviceName,
            String notFoundCode,
            String notFoundMessage,
            Supplier<ApiResponse<T>> call
    ) {
        try {
            ApiResponse<T> response = call.get();
            if (response == null || !response.success() || response.data() == null) {
                throw new DownstreamServiceException(serviceName, "empty or unsuccessful response");
            }
            return response.data();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new ResourceNotFoundException(notFoundCode, notFoundMessage);
            }
            if (ex.getStatusCode() == HttpStatus.FORBIDDEN) {
                throw new ForbiddenException("FORBIDDEN", "Access denied by " + serviceName);
            }
            if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                throw new UnauthorizedException("UNAUTHORIZED", "Authentication rejected by " + serviceName);
            }
            throw new DownstreamServiceException(serviceName, "HTTP " + ex.getStatusCode().value());
        } catch (RestClientException ex) {
            throw new DownstreamServiceException(serviceName, ex.getMessage());
        }
    }

    public static <T> Optional<T> executeOptional(String serviceName, Supplier<ApiResponse<T>> call) {
        try {
            ApiResponse<T> response = call.get();
            if (response == null || !response.success() || response.data() == null) {
                log.warn("Optional downstream call to {} returned empty/unsuccessful response", serviceName);
                return Optional.empty();
            }
            return Optional.of(response.data());
        } catch (HttpClientErrorException.NotFound ex) {
            log.debug("Optional downstream resource not found on {}", serviceName);
            return Optional.empty();
        } catch (RestClientException ex) {
            log.warn("Optional downstream call to {} failed (graceful fallback): {}", serviceName, ex.getMessage());
            return Optional.empty();
        }
    }
}
