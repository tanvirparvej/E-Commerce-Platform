package com.ecommerce.auth.application.command;

import com.ecommerce.auth.domain.exception.InvalidTokenException;
import com.ecommerce.auth.domain.model.RefreshToken;
import com.ecommerce.auth.domain.model.Role;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.infrastructure.cache.TokenBlacklistService;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import com.ecommerce.auth.infrastructure.security.RsaKeyProvider;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogoutCommandHandlerTest {

    @Mock
    private RefreshTokenWriteRepository refreshTokenRepository;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private JwtTokenService jwtTokenService;
    private LogoutCommandHandler handler;
    private UserAuth user;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        AuthProperties properties = new AuthProperties();
        jwtTokenService = new JwtTokenService(new RsaKeyProvider(properties), properties);
        TokenBlacklistService blacklistService = new TokenBlacklistService(redisTemplate);
        handler = new LogoutCommandHandler(refreshTokenRepository, jwtTokenService, blacklistService);
        user = new UserAuth(
                UUID.randomUUID(),
                "logout@example.com",
                "hash",
                Set.of(new Role(1, "ROLE_CUSTOMER"))
        );
    }

    @Test
    void blacklistsJtiInRedisAndRevokesRefreshToken() {
        String accessToken = jwtTokenService.generateAccessToken(user);
        JWTClaimsSet claims = jwtTokenService.parseAndVerify(accessToken);
        String rawRefresh = "opaque-refresh-token";
        String tokenHash = jwtTokenService.hashRefreshToken(rawRefresh);
        RefreshToken refreshToken = new RefreshToken(
                UUID.randomUUID(),
                user,
                tokenHash,
                Instant.now().plus(7, ChronoUnit.DAYS)
        );

        when(refreshTokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(refreshToken));

        handler.handle(new LogoutCommand(accessToken, rawRefresh));

        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);
        verify(valueOperations).set(
                eq("auth:blacklist:" + claims.getJWTID()),
                eq("revoked"),
                ttlCaptor.capture()
        );
        assertThat(ttlCaptor.getValue()).isPositive().isLessThanOrEqualTo(Duration.ofMinutes(15));
        assertThat(refreshToken.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(refreshToken);
    }

    @Test
    void rejectsMalformedAccessTokenOnLogout() {
        assertThatThrownBy(() -> handler.handle(new LogoutCommand("not-a-jwt", null)))
                .isInstanceOf(InvalidTokenException.class);
    }
}
