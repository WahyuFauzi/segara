package io.segara.app.security;

import io.segara.app.config.SegaraProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthSecretGuardTest {

    private static final String STRONG_SECRET =
            "a-production-secret-that-is-longer-than-32-bytes";

    @Test
    void allowsTheDevSecretOnDevelopmentProfiles() {
        SegaraProperties properties = new SegaraProperties();
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("h2");

        assertDoesNotThrow(() -> new AuthSecretGuard(properties, environment).run(null));
    }

    @Test
    void treatsTheDefaultProfileAsDevelopment() {
        SegaraProperties properties = new SegaraProperties();
        MockEnvironment environment = new MockEnvironment();
        environment.setDefaultProfiles("h2");

        assertDoesNotThrow(() -> new AuthSecretGuard(properties, environment).run(null));
    }

    @Test
    void failsFastWhenPostgresUsesTheDevSecret() {
        SegaraProperties properties = new SegaraProperties();
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("postgres");

        assertThrows(
                IllegalStateException.class,
                () -> new AuthSecretGuard(properties, environment).run(null));
    }

    @Test
    void failsFastWhenTheSecretIsTooShort() {
        SegaraProperties properties = new SegaraProperties();
        properties.getAuth().setSecret("short-secret");
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("postgres");

        assertThrows(
                IllegalStateException.class,
                () -> new AuthSecretGuard(properties, environment).run(null));
    }

    @Test
    void acceptsAStrongSecretOutsideDevelopment() {
        SegaraProperties properties = new SegaraProperties();
        properties.getAuth().setSecret(STRONG_SECRET);
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("postgres");

        assertDoesNotThrow(() -> new AuthSecretGuard(properties, environment).run(null));
    }
}
