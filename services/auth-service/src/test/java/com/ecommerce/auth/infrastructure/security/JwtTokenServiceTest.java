package com.ecommerce.auth.infrastructure.security;

import com.ecommerce.auth.domain.exception.InvalidTokenException;
import com.ecommerce.auth.domain.model.Role;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private RsaKeyProvider rsaKeyProvider;
    private JwtTokenService jwtTokenService;

    @BeforeEach
    void setUp() {
        AuthProperties properties = new AuthProperties();
        properties.setIssuer("auth-service");
        properties.setAccessTokenTtl(Duration.ofMinutes(15));
        properties.setRefreshTokenTtl(Duration.ofDays(7));
        rsaKeyProvider = new RsaKeyProvider(properties);
        jwtTokenService = new JwtTokenService(rsaKeyProvider, properties);
    }

    @Test
    void generateAccessTokenCreatesValidRs256JwtWithExpectedClaims() throws Exception {
        UUID userId = UUID.randomUUID();
        UserAuth user = new UserAuth(
                userId,
                "customer@example.com",
                "$2a$10$hash",
                Set.of(new Role(1, "ROLE_CUSTOMER"))
        );

        String token = jwtTokenService.generateAccessToken(user);

        Map<String, Object> jwksJson = rsaKeyProvider.getPublicJwkSetJson();
        JWKSet publicSet = JWKSet.parse(jwksJson);
        RSAKey publicKey = (RSAKey) publicSet.getKeys().getFirst();
        JWSVerifier verifier = new RSASSAVerifier(publicKey.toRSAPublicKey());

        SignedJWT parsed = SignedJWT.parse(token);
        assertThat(parsed.verify(verifier)).isTrue();
        assertThat(parsed.getHeader().getKeyID()).isEqualTo(rsaKeyProvider.getKeyId());

        JWTClaimsSet claims = parsed.getJWTClaimsSet();
        assertThat(claims.getSubject()).isEqualTo(userId.toString());
        assertThat(claims.getStringClaim("email")).isEqualTo("customer@example.com");
        assertThat(claims.getStringListClaim("roles")).containsExactly("ROLE_CUSTOMER");
        assertThat(claims.getJWTID()).isNotBlank();
        assertThat(claims.getIssuer()).isEqualTo("auth-service");
        assertThat(claims.getExpirationTime()).isAfter(claims.getIssueTime());
    }

    @Test
    void parseAndVerifyRejectsTamperedToken() {
        UserAuth user = new UserAuth(
                UUID.randomUUID(),
                "customer@example.com",
                "$2a$10$hash",
                Set.of(new Role(1, "ROLE_CUSTOMER"))
        );
        String token = jwtTokenService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThatThrownBy(() -> jwtTokenService.parseAndVerify(tampered))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void refreshTokensAreOpaqueAndDeterministicallyHashedWithSha256() {
        String raw1 = jwtTokenService.generateOpaqueRefreshToken();
        String raw2 = jwtTokenService.generateOpaqueRefreshToken();

        assertThat(raw1).isNotBlank().isNotEqualTo(raw2);
        String hash1 = jwtTokenService.hashRefreshToken(raw1);
        assertThat(hash1).hasSize(64).isEqualTo(jwtTokenService.hashRefreshToken(raw1));
        assertThat(hash1).isNotEqualTo(jwtTokenService.hashRefreshToken(raw2));
    }
}
