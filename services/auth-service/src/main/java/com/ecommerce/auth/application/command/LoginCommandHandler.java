package com.ecommerce.auth.application.command;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.domain.exception.AccountDisabledException;
import com.ecommerce.auth.domain.exception.InvalidCredentialsException;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.domain.repository.UserAuthWriteRepository;
import com.ecommerce.auth.infrastructure.cache.LoginAttemptService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Authenticates credentials, enforces Redis brute-force protection, and issues tokens.
 */
@Service
public class LoginCommandHandler {

    private final UserAuthWriteRepository userAuthRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;
    private final AuthTokenIssuer authTokenIssuer;

    public LoginCommandHandler(
            UserAuthWriteRepository userAuthRepository,
            PasswordEncoder passwordEncoder,
            LoginAttemptService loginAttemptService,
            AuthTokenIssuer authTokenIssuer
    ) {
        this.userAuthRepository = userAuthRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptService = loginAttemptService;
        this.authTokenIssuer = authTokenIssuer;
    }

    @Transactional
    public AuthTokensResponse handle(LoginCommand command) {
        String normalizedEmail = command.email().trim().toLowerCase(Locale.ROOT);
        loginAttemptService.assertNotLocked(normalizedEmail);

        UserAuth user = userAuthRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElse(null);

        if (user == null || !passwordEncoder.matches(command.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailedAttempt(normalizedEmail);
            throw new InvalidCredentialsException();
        }

        if (!user.isActive()) {
            throw new AccountDisabledException();
        }

        loginAttemptService.clearAttempts(normalizedEmail);
        return authTokenIssuer.issueTokens(user);
    }
}
