package com.ecommerce.user.application.command;

import java.util.UUID;

/**
 * Command to idempotently provision a customer profile from a user registration event.
 */
public record ProvisionUserProfileCommand(
        UUID eventId,
        String eventType,
        UUID userId,
        String email,
        String firstName,
        String lastName
) {
}
