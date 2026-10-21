package io.segara.app.security;

import io.segara.app.config.SegaraProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Refuses to boot a non-development profile with the demo JWT secret.
 *
 * <p>The development profiles (h2/dev/test/local) may use the built-in secret
 * because they only run on a developer machine. Postgres/prod must inject a
 * real {@code SEGARA_AUTH_SECRET} of at least 32 bytes.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthSecretGuard implements ApplicationRunner {

    static final String DEV_SECRET =
            "dev-only-segara-auth-secret-change-me-0123456789abcdef";

    private static final int MIN_SECRET_BYTES = 32;

    private static final Logger log = LoggerFactory.getLogger(AuthSecretGuard.class);

    private final SegaraProperties properties;
    private final Environment environment;

    public AuthSecretGuard(SegaraProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String secret = properties.getAuth().getSecret();

        if (environment.matchesProfiles("h2 | dev | test | local")) {
            if (secret == null || secret.isBlank() || DEV_SECRET.equals(secret)) {
                log.warn("Using the development JWT secret; set SEGARA_AUTH_SECRET "
                        + "before exposing this instance outside a developer machine");
            }
            return;
        }

        if (secret == null || secret.isBlank() || DEV_SECRET.equals(secret)) {
            throw new IllegalStateException(
                    "SEGARA_AUTH_SECRET must be set to a non-default value in profile(s) "
                            + String.join(",", environment.getActiveProfiles()));
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "SEGARA_AUTH_SECRET must be at least " + MIN_SECRET_BYTES + " bytes");
        }
    }
}
