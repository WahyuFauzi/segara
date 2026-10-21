package io.segara.app.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "segara")
public class SegaraProperties {

    private final Auth auth = new Auth();

    private final Outbox outbox = new Outbox();

    private final Security security = new Security();

    public Auth getAuth() {
        return auth;
    }

    public Outbox getOutbox() {
        return outbox;
    }

    public Security getSecurity() {
        return security;
    }

    public static class Auth {

        /**
         * HMAC secret used to sign JWTs. Must be at least 32 bytes. Override in
         * every non-local environment via SEGARA_AUTH_SECRET.
         */
        private String secret = "dev-only-segara-auth-secret-change-me-0123456789abcdef";

        /**
         * Access token lifetime in minutes.
         */
        private long tokenTtlMinutes = 60;

        /**
         * Seeds the demo tenant and admin/maker/checker users at startup when
         * they do not exist. Flyway V3 seeds them for Postgres; this keeps the
         * H2 dev/test profile working without Flyway.
         */
        private boolean seedEnabled = true;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getTokenTtlMinutes() {
            return tokenTtlMinutes;
        }

        public void setTokenTtlMinutes(long tokenTtlMinutes) {
            this.tokenTtlMinutes = tokenTtlMinutes;
        }

        public boolean isSeedEnabled() {
            return seedEnabled;
        }

        public void setSeedEnabled(boolean seedEnabled) {
            this.seedEnabled = seedEnabled;
        }
    }

    public static class Security {

        /**
         * Emits Strict-Transport-Security. Enable only when the app is served
         * over TLS (typically the postgres/prod profile).
         */
        private boolean hstsEnabled = false;

        public boolean isHstsEnabled() {
            return hstsEnabled;
        }

        public void setHstsEnabled(boolean hstsEnabled) {
            this.hstsEnabled = hstsEnabled;
        }
    }

    public static class Outbox {

        private boolean enabled = false;
        private long pollIntervalMs = 2000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public long getPollIntervalMs() {
            return pollIntervalMs;
        }

        public void setPollIntervalMs(long pollIntervalMs) {
            this.pollIntervalMs = pollIntervalMs;
        }
    }
}
