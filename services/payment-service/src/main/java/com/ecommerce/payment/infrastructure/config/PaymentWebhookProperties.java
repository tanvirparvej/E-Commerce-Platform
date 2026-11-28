package com.ecommerce.payment.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Configuration properties holding HMAC-SHA256 secrets for payment provider webhook verification.
 */
@Component
@ConfigurationProperties(prefix = "payment.webhook")
public class PaymentWebhookProperties {

    private String secret = "dev-webhook-hmac-secret-change-in-prod";
    private Map<String, String> providerSecrets = new HashMap<>();

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public Map<String, String> getProviderSecrets() {
        return providerSecrets;
    }

    public void setProviderSecrets(Map<String, String> providerSecrets) {
        this.providerSecrets = providerSecrets != null ? providerSecrets : new HashMap<>();
    }

    public String resolveSecretForProvider(String provider) {
        if (provider != null && !provider.isBlank()) {
            String key = provider.trim().toLowerCase(Locale.ROOT);
            String specific = providerSecrets.get(key);
            if (specific != null && !specific.isBlank()) {
                return specific;
            }
        }
        return secret;
    }
}
