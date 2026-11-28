package com.ecommerce.order.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Shipping address snapshot provided at checkout.
 */
public record ShippingAddressDto(
        @NotBlank(message = "Recipient name is required")
        String recipientName,

        @NotBlank(message = "Address line1 is required")
        String line1,

        String line2,

        @NotBlank(message = "City is required")
        String city,

        @NotBlank(message = "State is required")
        String state,

        @NotBlank(message = "Postal code is required")
        String postalCode,

        @NotBlank(message = "Country is required")
        String country,

        String phone
) {
}
