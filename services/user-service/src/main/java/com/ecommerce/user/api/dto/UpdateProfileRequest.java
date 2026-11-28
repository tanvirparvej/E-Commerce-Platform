package com.ecommerce.user.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for updating the authenticated user's profile.
 */
public record UpdateProfileRequest(
        @NotBlank(message = "firstName must not be blank")
        @Size(max = 100, message = "firstName must not exceed 100 characters")
        String firstName,

        @NotBlank(message = "lastName must not be blank")
        @Size(max = 100, message = "lastName must not exceed 100 characters")
        String lastName,

        @Size(max = 30, message = "phone must not exceed 30 characters")
        String phone,

        @Size(max = 500, message = "avatarUrl must not exceed 500 characters")
        String avatarUrl
) {
}
