package com.ecommerce.user.api.dto;

import com.ecommerce.user.domain.model.UserProfile;

import java.time.Instant;
import java.util.UUID;

/**
 * Read projection DTO representing a customer's profile.
 */
public record UserProfileResponse(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        String phone,
        String avatarUrl,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserProfileResponse from(UserProfile profile) {
        return new UserProfileResponse(
                profile.getUserId(),
                profile.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getPhone(),
                profile.getAvatarUrl(),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}
