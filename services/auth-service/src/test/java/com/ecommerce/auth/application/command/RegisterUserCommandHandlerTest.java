package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.exception.EmailAlreadyExistsException;
import com.ecommerce.auth.domain.model.AuthOutboxEvent;
import com.ecommerce.auth.domain.model.RefreshToken;
import com.ecommerce.auth.domain.model.Role;
import com.ecommerce.auth.domain.model.RoleName;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.AuthOutboxRepository;
import com.ecommerce.auth.domain.repository.RefreshTokenWriteRepository;
import com.ecommerce.auth.domain.repository.RoleWriteRepository;
import com.ecommerce.auth.domain.repository.UserAuthWriteRepository;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.auth.infrastructure.messaging.OutboxPoller;
import com.ecommerce.auth.infrastructure.security.JwtTokenService;
import com.ecommerce.auth.infrastructure.security.RsaKeyProvider;
import com.ecommerce.common.outbox.OutboxStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegisterUserCommandHandlerTest {

    @Mock
    private UserAuthWriteRepository userAuthRepository;
    @Mock
    private RoleWriteRepository roleRepository;
    @Mock
    private AuthOutboxRepository outboxRepository;
    @Mock
    private RefreshTokenWriteRepository refreshTokenRepository;

    private PasswordEncoder passwordEncoder;
    private RegisterUserCommandHandler handler;

    @BeforeEach
    void setUp() {
        AuthProperties properties = new AuthProperties();
        JwtTokenService jwtTokenService = new JwtTokenService(new RsaKeyProvider(properties), properties);
        AuthTokenIssuer tokenIssuer = new AuthTokenIssuer(jwtTokenService, refreshTokenRepository);
        passwordEncoder = new BCryptPasswordEncoder();
        handler = new RegisterUserCommandHandler(
                userAuthRepository,
                roleRepository,
                outboxRepository,
                passwordEncoder,
                tokenIssuer,
                new ObjectMapper()
        );
    }

    @Test
    void registersCustomerPersistsOutboxEventAndReturnsTokens() {
        when(userAuthRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_CUSTOMER.name()))
                .thenReturn(Optional.of(new Role(1, RoleName.ROLE_CUSTOMER.name())));
        when(userAuthRepository.save(any(UserAuth.class))).thenAnswer(inv -> inv.getArgument(0));
        when(outboxRepository.save(any(AuthOutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthTokensResponse response = handler.handle(
                new RegisterUserCommand("  Alice@Example.com ", "Str0ngPass!", "Alice", "Smith")
        );

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900L);

        ArgumentCaptor<UserAuth> userCaptor = ArgumentCaptor.forClass(UserAuth.class);
        verify(userAuthRepository).save(userCaptor.capture());
        UserAuth savedUser = userCaptor.getValue();
        assertThat(savedUser.getEmail()).isEqualTo("alice@example.com");
        assertThat(passwordEncoder.matches("Str0ngPass!", savedUser.getPasswordHash())).isTrue();
        assertThat(savedUser.getRoleNames()).containsExactly("ROLE_CUSTOMER");

        ArgumentCaptor<AuthOutboxEvent> outboxCaptor = ArgumentCaptor.forClass(AuthOutboxEvent.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        AuthOutboxEvent outbox = outboxCaptor.getValue();
        assertThat(outbox.getEventType()).isEqualTo(OutboxPoller.EVENT_USER_REGISTERED);
        assertThat(outbox.getAggregateId()).isEqualTo(savedUser.getId().toString());
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getPayload()).contains("alice@example.com", "Alice", "Smith");

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void throwsConflictWhenEmailAlreadyExists() {
        when(userAuthRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> handler.handle(
                new RegisterUserCommand("alice@example.com", "Str0ngPass!", "Alice", "Smith")
        )).isInstanceOf(EmailAlreadyExistsException.class);

        verify(userAuthRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }
}
