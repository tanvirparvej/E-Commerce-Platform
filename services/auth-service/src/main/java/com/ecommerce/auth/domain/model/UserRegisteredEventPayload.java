package com.ecommerce.auth.domain.model;

import java.util.UUID;

/**
 * Payload emitted when a new user registers, consumed by user-service and notification-service.
 */
public record UserRegisteredEventPayload(
        UUID userId,
        String email,
        String firstName,
        String lastName
) {
}
