package com.ecommerce.user.application.query;

import java.util.UUID;

/**
 * Query to list all addresses belonging to the authenticated customer.
 */
public record ListMyAddressesQuery(UUID userId) {
}
