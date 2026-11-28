package com.ecommerce.user.api.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating or updating a customer address.
 */
public record AddressRequest(
        @NotBlank(message = "label must not be blank")
        @Size(max = 60, message = "label must not exceed 60 characters")
        String label,

        @NotBlank(message = "recipientName must not be blank")
        @Size(max = 150, message = "recipientName must not exceed 150 characters")
        String recipientName,

        @NotBlank(message = "line1 must not be blank")
        @Size(max = 255, message = "line1 must not exceed 255 characters")
        String line1,

        @Size(max = 255, message = "line2 must not exceed 255 characters")
        String line2,

        @NotBlank(message = "city must not be blank")
        @Size(max = 100, message = "city must not exceed 100 characters")
        String city,

        @Size(max = 100, message = "state must not exceed 100 characters")
        String state,

        @NotBlank(message = "postalCode must not be blank")
        @Size(max = 30, message = "postalCode must not exceed 30 characters")
        String postalCode,

        @NotBlank(message = "country must not be blank")
        @Size(max = 100, message = "country must not exceed 100 characters")
        String country,

        @JsonProperty("isDefault")
        @JsonAlias("default")
        boolean isDefault
) {
}
