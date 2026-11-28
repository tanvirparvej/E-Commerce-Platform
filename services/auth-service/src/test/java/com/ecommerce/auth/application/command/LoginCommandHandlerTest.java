package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.exception.AccountLockedException;
import com.ecommerce.auth.domain.exception.InvalidCredentialsException;
import com.ecommerce.auth.domain.model.RefreshToken;
import com.ecommerce.auth.domain.model.Role;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.domain.repository.UserAuthWriteRepository;
import com.ecommerce.auth.infrastructure.cache.LoginAttemptService;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import com.ecommerce.auth.infrastructure.security.RsaKeyProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginCommandHandlerTest {

    @Mock
    private UserAuthWriteRepository userAuthRepository;
    @Mock
    private RefreshTokenWriteRepository refreshTokenRepository;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private PasswordEncoder passwordEncoder;
    private LoginCommandHandler handler;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        AuthProperties properties = new AuthProperties();
        properties.setMaxLoginAttempts(5);
        properties.setLoginLockDuration(Duration.ofMinutes(15));

        JwtTokenService jwtTokenService = new JwtTokenService(new RsaKeyProvider(properties), properties);
        AuthTokenIssuer tokenIssuer = new AuthTokenIssuer(jwtTokenService, refreshTokenRepository);
        LoginAttemptService loginAttemptService = new LoginAttemptService(redisTemplate, properties);
        passwordEncoder = new BCryptPasswordEncoder();

        handler = new LoginCommandHandler(
                userAuthRepository,
                passwordEncoder,
                loginAttemptService,
                tokenIssuer
        );
    }

    @Test
    void loginSuccessClearsAttemptsAndIssuesTokens() {
        UserAuth user = new UserAuth(
                UUID.randomUUID(),
                "bob@example.com",
                passwordEncoder.encode("Secret123!"),
                Set.of(new Role(1, "ROLE_CUSTOMER"))
        );

        when(valueOperations.get("auth:login_attempts:bob@example.com")).thenReturn(null);
        when(userAuthRepository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(user));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthTokensResponse tokens = handler.handle(new LoginCommand("Bob@Example.com", "Secret123!"));

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).isNotBlank();
        verify(redisTemplate).delete("auth:login_attempts:bob@example.com");
    }

    @Test
    void invalidPasswordIncrementsAttemptCounterAndSets15mTtl() {
        UserAuth user = new UserAuth(
                UUID.randomUUID(),
                "bob@example.com",
                passwordEncoder.encode("Secret123!"),
                Set.of(new Role(1, "ROLE_CUSTOMER"))
        );

        when(valueOperations.get("auth:login_attempts:bob@example.com")).thenReturn("0");
        when(userAuthRepository.findByEmailIgnoreCase("bob@example.com")).thenReturn(Optional.of(user));
        when(valueOperations.increment("auth:login_attempts:bob@example.com")).thenReturn(1L);

        assertThatThrownBy(() -> handler.handle(new LoginCommand("bob@example.com", "WrongPass!")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(valueOperations).increment("auth:login_attempts:bob@example.com");
        verify(redisTemplate).expire("auth:login_attempts:bob@example.com", Duration.ofMinutes(15));
    }

    @Test
    void bruteForceLockoutBlocksLoginWhenMaxAttemptsReached() {
        when(valueOperations.get("auth:login_attempts:bob@example.com")).thenReturn("5");

        assertThatThrownBy(() -> handler.handle(new LoginCommand("bob@example.com", "Secret123!")))
                .isInstanceOf(AccountLockedException.class);

        verify(userAuthRepository, never()).findByEmailIgnoreCase(any());
        verify(refreshTokenRepository, never()).save(any());
    }
}
