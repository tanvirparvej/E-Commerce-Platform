package com.ecommerce.auth.infrastructure.security;

import com.ecommerce.auth.infrastructure.config.AuthProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * Provides the RSA signing keypair and public JWKSet for RS256 JWT issuance and verification.
 */
@Component
public class RsaKeyProvider {

    private final RSAKey rsaKey;

    public RsaKeyProvider(AuthProperties properties) {
        String keyId = (properties.getKeyId() != null && !properties.getKeyId().isBlank())
                ? properties.getKeyId().trim()
                : UUID.randomUUID().toString();
        this.rsaKey = buildRsaKey(properties, keyId);
    }

    public RSAKey getRsaKey() {
        return rsaKey;
    }

    public String getKeyId() {
        return rsaKey.getKeyID();
    }

    public Map<String, Object> getPublicJwkSetJson() {
        return new JWKSet(rsaKey.toPublicJWK()).toJSONObject();
    }

    private static RSAKey buildRsaKey(AuthProperties properties, String keyId) {
        RSAPublicKey publicKey;
        RSAPrivateKey privateKey;

        if (hasText(properties.getRsaPublicKeyPem()) && hasText(properties.getRsaPrivateKeyPem())) {
            publicKey = parsePublicKey(properties.getRsaPublicKeyPem());
            privateKey = parsePrivateKey(properties.getRsaPrivateKeyPem());
        } else {
            KeyPair pair = generateKeyPair();
            publicKey = (RSAPublicKey) pair.getPublic();
            privateKey = (RSAPrivateKey) pair.getPrivate();
        }

        return new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .keyID(keyId)
                .build();
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA KeyPairGenerator unavailable", ex);
        }
    }

    private static RSAPublicKey parsePublicKey(String pem) {
        try {
            byte[] decoded = decodePem(pem, "PUBLIC KEY");
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return (RSAPublicKey) kf.generatePublic(new X509EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse RSA public key PEM", ex);
        }
    }

    private static RSAPrivateKey parsePrivateKey(String pem) {
        try {
            byte[] decoded = decodePem(pem, "PRIVATE KEY");
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return (RSAPrivateKey) kf.generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse RSA private key PEM", ex);
        }
    }

    private static byte[] decodePem(String pem, String type) {
        String normalized = pem
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s+", "");
        return Base64.getDecoder().decode(normalized);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
