package com.ecommerce.user.application.query;

import java.util.UUID;

/**
 * Internal query to retrieve and validate ownership of a customer address snapshot.
 */
public record GetInternalUserAddressQuery(UUID userId, UUID addressId) {
}
