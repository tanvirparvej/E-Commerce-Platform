package com.ecommerce.auth.api.controller;

import com.ecommerce.auth.api.dto.AuthTokensResponse;
import com.ecommerce.auth.application.command.LoginCommand;
import com.ecommerce.auth.application.command.LoginCommandHandler;
import com.ecommerce.auth.application.command.LogoutCommand;
import com.ecommerce.auth.application.command.LogoutCommandHandler;
import com.ecommerce.auth.application.command.RefreshTokenCommand;
import com.ecommerce.auth.application.command.RefreshTokenCommandHandler;
import com.ecommerce.auth.application.command.RegisterUserCommand;
import com.ecommerce.auth.application.command.RegisterUserCommandHandler;
import com.ecommerce.auth.application.query.GetJwksQuery;
import com.ecommerce.auth.application.query.GetJwksQueryHandler;
import com.ecommerce.auth.domain.exception.AccountLockedException;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.ecommerce.auth.infrastructure.config.SecurityConfig;
import com.ecommerce.auth.infrastructure.security.RsaKeyProvider;
import com.ecommerce.common.config.CommonKernelAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthCommandController.class, JwksController.class})
@Import({SecurityConfig.class, CommonKernelAutoConfiguration.class})
class AuthControllersWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegisterUserCommandHandler registerHandler;
    @MockitoBean
    private LoginCommandHandler loginHandler;
    @MockitoBean
    private RefreshTokenCommandHandler refreshHandler;
    @MockitoBean
    private LogoutCommandHandler logoutHandler;
    @MockitoBean
    private GetJwksQueryHandler jwksQueryHandler;

    @Test
    void registerReturns201CreatedWithApiResponse() throws Exception {
        when(registerHandler.handle(any(RegisterUserCommand.class)))
                .thenReturn(AuthTokensResponse.bearer("jwt-access", "opaque-refresh", 900L));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new@example.com",
                                  "password": "Password123!",
                                  "firstName": "New",
                                  "lastName": "User"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-access"))
                .andExpect(jsonPath("$.data.refreshToken").value("opaque-refresh"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900));
    }

    @Test
    void registerValidationFailureReturnsRfc7807ProblemDetail() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginReturns429ProblemDetailWhenBruteForceLocked() throws Exception {
        when(loginHandler.handle(any(LoginCommand.class))).thenThrow(new AccountLockedException());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "locked@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("TOO_MANY_LOGIN_ATTEMPTS"));
    }

    @Test
    void refreshReturns200WithNewTokens() throws Exception {
        when(refreshHandler.handle(any(RefreshTokenCommand.class)))
                .thenReturn(AuthTokensResponse.bearer("new-jwt", "new-refresh", 900L));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "old-refresh"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("new-jwt"))
                .andExpect(jsonPath("$.data.refreshToken").value("new-refresh"));
    }

    @Test
    void logoutExtractsBearerTokenAndRefreshToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer header-jwt-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "refreshToken": "body-refresh-token"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(logoutHandler).handle(new LogoutCommand("header-jwt-token", "body-refresh-token"));
    }

    @Test
    void jwksEndpointReturnsRsaPublicKeySet() throws Exception {
        RsaKeyProvider provider = new RsaKeyProvider(new AuthProperties());
        when(jwksQueryHandler.handle(any(GetJwksQuery.class))).thenReturn(provider.getPublicJwkSetJson());

        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys").isArray())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(jsonPath("$.keys[0].use").value("sig"))
                .andExpect(jsonPath("$.keys[0].kid").isNotEmpty());
    }
}
