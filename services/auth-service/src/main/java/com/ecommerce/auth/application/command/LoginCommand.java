package com.ecommerce.auth.application.command;

/**
 * Command to authenticate an existing user with email and password.
 */
public record LoginCommand(
        String email,
        String password
) {
}
