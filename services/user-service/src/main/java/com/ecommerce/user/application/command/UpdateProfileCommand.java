package com.ecommerce.user.application.command;

import java.util.UUID;

/**
 * Command to update a customer's profile details.
 */
public record UpdateProfileCommand(
        UUID userId,
        String firstName,
        String lastName,
        String phone,
        String avatarUrl
) {
}
