package com.ecommerce.payment.infrastructure.security;

import com.ecommerce.common.exception.UnauthorizedException;
import com.ecommerce.payment.infrastructure.config.PaymentWebhookProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Verifies inbound webhook HMAC-SHA256 {@code X-Webhook-Signature} headers using constant-time comparison.
 */
@Component
public class WebhookSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String SHA256_PREFIX = "sha256=";

    private final PaymentWebhookProperties webhookProperties;

    public WebhookSignatureVerifier(PaymentWebhookProperties webhookProperties) {
        this.webhookProperties = webhookProperties;
    }

    public void verifyOrThrow(String provider, String rawPayload, String signatureHeader) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new UnauthorizedException("MISSING_WEBHOOK_SIGNATURE", "Missing X-Webhook-Signature header");
        }
        String secret = webhookProperties.resolveSecretForProvider(provider);
        if (secret == null || secret.isBlank()) {
            throw new UnauthorizedException("WEBHOOK_SECRET_NOT_CONFIGURED", "Webhook secret is not configured");
        }
        String normalizedSignature = normalizeSignature(signatureHeader);
        String expectedHex = computeHmacSha256Hex(secret, rawPayload != null ? rawPayload : "");
        byte[] expectedBytes = expectedHex.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = normalizedSignature.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expectedBytes, actualBytes)) {
            throw new UnauthorizedException("INVALID_WEBHOOK_SIGNATURE", "Webhook signature verification failed");
        }
    }

    public static String computeHmacSha256Hex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(keySpec);
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", ex);
        }
    }

    private String normalizeSignature(String signatureHeader) {
        String trimmed = signatureHeader.trim();
        if (trimmed.regionMatches(true, 0, SHA256_PREFIX, 0, SHA256_PREFIX.length())) {
            trimmed = trimmed.substring(SHA256_PREFIX.length());
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}
