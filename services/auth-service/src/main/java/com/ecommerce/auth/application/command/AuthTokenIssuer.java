package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.model.RefreshToken;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Shared command-side helper that issues an RS256 access token and persists a hashed opaque refresh token.
 */
@Component
class AuthTokenIssuer {

    private final JwtTokenService jwtTokenService;
    private final RefreshTokenWriteRepository refreshTokenRepository;

    AuthTokenIssuer(
            JwtTokenService jwtTokenService,
            RefreshTokenWriteRepository refreshTokenRepository
    ) {
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    AuthTokensResponse issueTokens(UserAuth user) {
        String accessToken = jwtTokenService.generateAccessToken(user);
        String rawRefreshToken = jwtTokenService.generateOpaqueRefreshToken();
        String tokenHash = jwtTokenService.hashRefreshToken(rawRefreshToken);

        RefreshToken entity = new RefreshToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                jwtTokenService.refreshTokenExpiresAt()
        );
        refreshTokenRepository.save(entity);

        return AuthTokensResponse.bearer(
                accessToken,
                rawRefreshToken,
                jwtTokenService.accessTokenExpiresInSeconds()
        );
    }
}
