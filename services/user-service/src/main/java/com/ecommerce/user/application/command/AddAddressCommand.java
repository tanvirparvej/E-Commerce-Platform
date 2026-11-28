package com.ecommerce.user.application.command;

import java.util.UUID;

/**
 * Command to add a new address to a customer's address book.
 */
public record AddAddressCommand(
        UUID userId,
        String label,
        String recipientName,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean isDefault
) {
}
