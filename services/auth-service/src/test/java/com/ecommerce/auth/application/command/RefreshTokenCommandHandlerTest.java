package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.exception.InvalidRefreshTokenException;
import com.ecommerce.auth.domain.model.RefreshToken;
import com.ecommerce.auth.domain.model.Role;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import com.ecommerce.auth.infrastructure.security.RsaKeyProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCommandHandlerTest {

    @Mock
    private RefreshTokenWriteRepository refreshTokenRepository;

    private JwtTokenService jwtTokenService;
    private RefreshTokenCommandHandler handler;
    private UserAuth user;

    @BeforeEach
    void setUp() {
        AuthProperties properties = new AuthProperties();
        jwtTokenService = new JwtTokenService(new RsaKeyProvider(properties), properties);
        AuthTokenIssuer tokenIssuer = new AuthTokenIssuer(jwtTokenService, refreshTokenRepository);
        handler = new RefreshTokenCommandHandler(refreshTokenRepository, jwtTokenService, tokenIssuer);
        user = new UserAuth(
                UUID.randomUUID(),
                "user@example.com",
                "hash",
                Set.of(new Role(1, "ROLE_CUSTOMER"))
        );
    }

    @Test
    void rotatesValidRefreshTokenAndRevokesPreviousOne() {
        String rawRefresh = "raw-refresh-token-123";
        String tokenHash = jwtTokenService.hashRefreshToken(rawRefresh);
        RefreshToken existing = new RefreshToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                Instant.now().plus(7, ChronoUnit.DAYS)
        );

        when(refreshTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(existing));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthTokensResponse rotated = handler.handle(new RefreshTokenCommand(rawRefresh));

        assertThat(existing.isRevoked()).isTrue();
        assertThat(rotated.accessToken()).isNotBlank();
        assertThat(rotated.refreshToken()).isNotBlank().isNotEqualTo(rawRefresh);
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void rejectsRevokedRefreshToken() {
        String rawRefresh = "revoked-token";
        String tokenHash = jwtTokenService.hashRefreshToken(rawRefresh);
        RefreshToken existing = new RefreshToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                Instant.now().plus(7, ChronoUnit.DAYS)
        );
        existing.revoke();

        when(refreshTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> handler.handle(new RefreshTokenCommand(rawRefresh)))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void rejectsExpiredRefreshToken() {
        String rawRefresh = "expired-token";
        String tokenHash = jwtTokenService.hashRefreshToken(rawRefresh);
        RefreshToken existing = new RefreshToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                Instant.now().minus(1, ChronoUnit.MINUTES)
        );

        when(refreshTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> handler.handle(new RefreshTokenCommand(rawRefresh)))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }
}
