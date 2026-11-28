package com.ecommerce.user.application.command;

import java.util.UUID;

/**
 * Command to delete an address owned by a customer.
 */
public record DeleteAddressCommand(
        UUID userId,
        UUID addressId
) {
}
