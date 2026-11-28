package com.ecommerce.auth.infrastructure.security;

import com.ecommerce.auth.domain.exception.InvalidTokenException;
import com.ecommerce.auth.domain.model.UserAuth;
import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.ParseException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Issues RS256 access JWTs, verifies JWTs for logout blacklisting, and generates/hashes opaque refresh tokens.
 */
@Service
public class JwtTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RsaKeyProvider rsaKeyProvider;
    private final AuthProperties authProperties;

    public JwtTokenService(RsaKeyProvider rsaKeyProvider, AuthProperties authProperties) {
        this.rsaKeyProvider = rsaKeyProvider;
        this.authProperties = authProperties;
    }

    public String generateAccessToken(UserAuth user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(authProperties.getAccessTokenTtl());

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(user.getId().toString())
                .issuer(authProperties.getIssuer())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(expiresAt))
                .jwtID(UUID.randomUUID().toString())
                .claim("email", user.getEmail())
                .claim("roles", new ArrayList<>(user.getRoleNames()))
                .build();

        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(rsaKeyProvider.getKeyId())
                .type(JOSEObjectType.JWT)
                .build();

        SignedJWT signedJwt = new SignedJWT(header, claims);
        try {
            signedJwt.sign(new RSASSASigner(rsaKeyProvider.getRsaKey().toPrivateKey()));
            return signedJwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to sign RS256 access token", ex);
        }
    }

    public JWTClaimsSet parseAndVerify(String token) {
        try {
            SignedJWT signedJwt = SignedJWT.parse(token);
            boolean verified = signedJwt.verify(new RSASSAVerifier(rsaKeyProvider.getRsaKey().toRSAPublicKey()));
            if (!verified) {
                throw new InvalidTokenException("JWT signature verification failed");
            }
            return signedJwt.getJWTClaimsSet();
        } catch (ParseException | JOSEException ex) {
            throw new InvalidTokenException("Malformed or unverifiable JWT token");
        }
    }

    public String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashRefreshToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 MessageDigest unavailable", ex);
        }
    }

    public long accessTokenExpiresInSeconds() {
        return authProperties.getAccessTokenTtl().toSeconds();
    }

    public Instant refreshTokenExpiresAt() {
        return Instant.now().plus(authProperties.getRefreshTokenTtl());
    }
}
