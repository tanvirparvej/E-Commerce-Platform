package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.exception.AccountDisabledException;
import com.ecommerce.auth.domain.exception.InvalidRefreshTokenException;
import com.ecommerce.auth.domain.model.RefreshToken;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Validates and rotates an opaque refresh token, revoking the old token and issuing a fresh pair.
 */
@Service
public class RefreshTokenCommandHandler {

    private final RefreshTokenWriteRepository refreshTokenRepository;
    private final JwtTokenService jwtTokenService;
    private final AuthTokenIssuer authTokenIssuer;

    public RefreshTokenCommandHandler(
            RefreshTokenWriteRepository refreshTokenRepository,
            JwtTokenService jwtTokenService,
            AuthTokenIssuer authTokenIssuer
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtTokenService = jwtTokenService;
        this.authTokenIssuer = authTokenIssuer;
    }

    @Transactional
    public AuthTokensResponse handle(RefreshTokenCommand command) {
        String tokenHash = jwtTokenService.hashRefreshToken(command.refreshToken());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);

        if (existing.isRevoked() || existing.isExpired(Instant.now())) {
            throw new InvalidRefreshTokenException();
        }

        UserAuth user = existing.getUser();
        if (!user.isActive()) {
            throw new AccountDisabledException();
        }

        existing.revoke();
        refreshTokenRepository.save(existing);

        return authTokenIssuer.issueTokens(user);
    }
}
