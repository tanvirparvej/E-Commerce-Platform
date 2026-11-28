package com.ecommerce.user.application.query;

import java.util.UUID;

/**
 * Query to fetch the authenticated customer's profile.
 */
public record GetMyProfileQuery(UUID userId) {
}
