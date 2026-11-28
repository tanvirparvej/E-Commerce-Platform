package com.ecommerce.user.application.command;

import java.util.UUID;

/**
 * Command to update an existing address owned by a customer.
 */
public record UpdateAddressCommand(
        UUID userId,
        UUID addressId,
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
