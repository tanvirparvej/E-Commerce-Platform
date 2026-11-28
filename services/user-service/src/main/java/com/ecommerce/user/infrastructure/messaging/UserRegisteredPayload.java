package com.ecommerce.user.infrastructure.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * Payload carried inside the {@code auth.user.registered} {@code BaseEvent} envelope.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserRegisteredPayload(
        UUID userId,
        String email,
        String firstName,
        String lastName
) {
}
