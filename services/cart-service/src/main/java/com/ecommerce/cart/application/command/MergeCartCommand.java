package com.ecommerce.cart.application.command;

import java.util.UUID;

/**
 * Command to merge an anonymous guest cart into an authenticated user's cart.
 */
public record MergeCartCommand(
        UUID userId,
        String guestToken
) {
}
