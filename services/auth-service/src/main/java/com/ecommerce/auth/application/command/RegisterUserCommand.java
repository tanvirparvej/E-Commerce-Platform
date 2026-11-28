package com.ecommerce.auth.application.command;

/**
 * Command to register a new customer user.
 */
public record RegisterUserCommand(
        String email,
        String password,
        String firstName,
        String lastName
) {
}
