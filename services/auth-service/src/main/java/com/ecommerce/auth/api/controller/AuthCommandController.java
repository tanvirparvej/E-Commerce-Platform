package com.ecommerce.auth.api.controller;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.api.dto.LoginRequest;
import com.ecommerce.auth.api.dto.LogoutRequest;
import com.ecommerce.auth.api.dto.RefreshTokenRequest;
import com.ecommerce.auth.api.dto.RegisterRequest;
import com.ecommerce.auth.application.command.LoginCommand;
import com.ecommerce.auth.application.command.LoginCommandHandler;
import com.ecommerce.auth.application.command.LogoutCommand;
import com.ecommerce.auth.application.command.LogoutCommandHandler;
import com.ecommerce.auth.application.command.RefreshTokenCommand;
import com.ecommerce.auth.application.command.RefreshTokenCommandHandler;
import com.ecommerce.auth.application.command.RegisterUserCommand;
import com.ecommerce.auth.application.command.RegisterUserCommandHandler;
import com.ecommerce.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Command REST controller for authentication lifecycle endpoints.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Register, login, refresh token rotation, and logout")
public class AuthCommandController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final RegisterUserCommandHandler registerHandler;
    private final LoginCommandHandler loginHandler;
    private final RefreshTokenCommandHandler refreshHandler;
    private final LogoutCommandHandler logoutHandler;

    public AuthCommandController(
            RegisterUserCommandHandler registerHandler,
            LoginCommandHandler loginHandler,
            RefreshTokenCommandHandler refreshHandler,
            LogoutCommandHandler logoutHandler
    ) {
        this.registerHandler = registerHandler;
        this.loginHandler = loginHandler;
        this.refreshHandler = refreshHandler;
        this.logoutHandler = logoutHandler;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new customer account")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthTokensResponse tokens = registerHandler.handle(new RegisterUserCommand(
                request.email(),
                request.password(),
                request.firstName(),
                request.lastName()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(tokens));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate with email and password")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthTokensResponse tokens = loginHandler.handle(new LoginCommand(
                request.email(),
                request.password()
        ));
        return ResponseEntity.ok(ApiResponse.ok(tokens));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate an opaque refresh token")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        AuthTokensResponse tokens = refreshHandler.handle(new RefreshTokenCommand(request.refreshToken()));
        return ResponseEntity.ok(ApiResponse.ok(tokens));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke refresh token and blacklist access token jti")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody(required = false) LogoutRequest request
    ) {
        String accessToken = extractBearerToken(authorizationHeader);
        String refreshToken = request != null ? request.refreshToken() : null;
        logoutHandler.handle(new LogoutCommand(accessToken, refreshToken));
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    private static String extractBearerToken(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith(BEARER_PREFIX)) {
            return authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
