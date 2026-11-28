package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.exception.EmailAlreadyExistsException;
import com.ecommerce.auth.domain.exception.RoleNotFoundException;
import com.ecommerce.auth.domain.model.AuthOutboxEvent;
import com.ecommerce.auth.domain.model.Role;
import com.ecommerce.auth.domain.model.RoleName;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.model.UserRegisteredEventPayload;
import com.ecommerce.auth.domain.repository.AuthOutboxRepository;
import com.ecommerce.auth.domain.repository.RoleWriteRepository;
import com.ecommerce.auth.domain.repository.UserAuthWriteRepository;
import com.ecommerce.auth.infrastructure.messaging.OutboxPoller;
import com.ecommerce.common.correlation.CorrelationIdConstants;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Handles customer registration, ROLE_CUSTOMER assignment, outbox event persistence, and initial token issuance.
 */
@Service
public class RegisterUserCommandHandler {

    private final UserAuthWriteRepository userAuthRepository;
    private final RoleWriteRepository roleRepository;
    private final AuthOutboxRepository outboxRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenIssuer authTokenIssuer;
    private final ObjectMapper objectMapper;

    public RegisterUserCommandHandler(
            UserAuthWriteRepository userAuthRepository,
            RoleWriteRepository roleRepository,
            AuthOutboxRepository outboxRepository,
            PasswordEncoder passwordEncoder,
            AuthTokenIssuer authTokenIssuer,
            ObjectMapper objectMapper
    ) {
        this.userAuthRepository = userAuthRepository;
        this.roleRepository = roleRepository;
        this.outboxRepository = outboxRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenIssuer = authTokenIssuer;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AuthTokensResponse handle(RegisterUserCommand command) {
        String normalizedEmail = command.email().trim().toLowerCase(Locale.ROOT);
        if (userAuthRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }

        Role customerRole = roleRepository.findByName(RoleName.ROLE_CUSTOMER.name())
                .orElseThrow(() -> new RoleNotFoundException(RoleName.ROLE_CUSTOMER.name()));

        UserAuth user = new UserAuth(
                UUID.randomUUID(),
                normalizedEmail,
                passwordEncoder.encode(command.password()),
                Set.of(customerRole)
        );
        userAuthRepository.save(user);

        UserRegisteredEventPayload eventPayload = new UserRegisteredEventPayload(
                user.getId(),
                user.getEmail(),
                command.firstName(),
                command.lastName()
        );
        AuthOutboxEvent outboxEvent = new AuthOutboxEvent(
                UUID.randomUUID(),
                "UserAuth",
                user.getId().toString(),
                OutboxPoller.EVENT_USER_REGISTERED,
                serializePayload(eventPayload),
                CorrelationIdConstants.currentOrGenerate()
        );
        outboxRepository.save(outboxEvent);

        return authTokenIssuer.issueTokens(user);
    }

    private String serializePayload(UserRegisteredEventPayload payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize UserRegisteredEvent payload", ex);
        }
    }
}
