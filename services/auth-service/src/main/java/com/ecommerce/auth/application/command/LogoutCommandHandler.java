package com.ecommerce.auth.application.command;

import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.infrastructure.cache.TokenBlacklistService;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import com.nimbusds.jwt.JWTClaimsSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

/**
 * Revokes the presented refresh token and blacklists the access token jti in Redis.
 */
@Service
public class LogoutCommandHandler {

    private final RefreshTokenWriteRepository refreshTokenRepository;
    private final JwtTokenService jwtTokenService;
    private final TokenBlacklistService tokenBlacklistService;

    public LogoutCommandHandler(
            RefreshTokenWriteRepository refreshTokenRepository,
            JwtTokenService jwtTokenService,
            TokenBlacklistService tokenBlacklistService
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtTokenService = jwtTokenService;
        this.tokenBlacklistService = tokenBlacklistService;
    }

    @Transactional
    public void handle(LogoutCommand command) {
        if (command.accessToken() != null && !command.accessToken().isBlank()) {
            JWTClaimsSet claims = jwtTokenService.parseAndVerify(command.accessToken());
            Date expiresAt = claims.getExpirationTime();
            tokenBlacklistService.blacklist(
                    claims.getJWTID(),
                    expiresAt != null ? expiresAt.toInstant() : null
            );
        }

        if (command.refreshToken() != null && !command.refreshToken().isBlank()) {
            String tokenHash = jwtTokenService.hashRefreshToken(command.refreshToken());
            refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
                if (!token.isRevoked()) {
                    token.revoke();
                    refreshTokenRepository.save(token);
                }
            });
        }
    }
}
