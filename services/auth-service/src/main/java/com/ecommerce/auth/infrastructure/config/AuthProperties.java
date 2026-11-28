package com.ecommerce.auth.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Strongly typed configuration properties for auth-service token lifetimes, security, and outbox polling.
 */
@ConfigurationProperties(prefix = "auth")
public class AuthProperties {

    private String issuer = "auth-service";
    private Duration accessTokenTtl = Duration.ofMinutes(15);
    private Duration refreshTokenTtl = Duration.ofDays(7);
    private int maxLoginAttempts = 5;
    private Duration loginLockDuration = Duration.ofMinutes(15);
    private String keyId;
    private String rsaPublicKeyPem;
    private String rsaPrivateKeyPem;
    private Outbox outbox = new Outbox();

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    public void setAccessTokenTtl(Duration accessTokenTtl) {
        this.accessTokenTtl = accessTokenTtl;
    }

    public Duration getRefreshTokenTtl() {
        return refreshTokenTtl;
    }

    public void setRefreshTokenTtl(Duration refreshTokenTtl) {
        this.refreshTokenTtl = refreshTokenTtl;
    }

    public int getMaxLoginAttempts() {
        return maxLoginAttempts;
    }

    public void setMaxLoginAttempts(int maxLoginAttempts) {
        this.maxLoginAttempts = maxLoginAttempts;
    }

    public Duration getLoginLockDuration() {
        return loginLockDuration;
    }

    public void setLoginLockDuration(Duration loginLockDuration) {
        this.loginLockDuration = loginLockDuration;
    }

    public String getKeyId() {
        return keyId;
    }

    public void setKeyId(String keyId) {
        this.keyId = keyId;
    }

    public String getRsaPublicKeyPem() {
        return rsaPublicKeyPem;
    }

    public void setRsaPublicKeyPem(String rsaPublicKeyPem) {
        this.rsaPublicKeyPem = rsaPublicKeyPem;
    }

    public String getRsaPrivateKeyPem() {
        return rsaPrivateKeyPem;
    }

    public void setRsaPrivateKeyPem(String rsaPrivateKeyPem) {
        this.rsaPrivateKeyPem = rsaPrivateKeyPem;
    }

    public Outbox getOutbox() {
        return outbox;
    }

    public void setOutbox(Outbox outbox) {
        this.outbox = outbox;
    }

    public static class Outbox {
        private long pollIntervalMs = 1000L;
        private int batchSize = 50;

        public long getPollIntervalMs() {
            return pollIntervalMs;
        }

        public void setPollIntervalMs(long pollIntervalMs) {
            this.pollIntervalMs = pollIntervalMs;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }
    }
}
