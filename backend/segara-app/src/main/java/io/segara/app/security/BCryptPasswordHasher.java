package io.segara.app.security;

import io.segara.core.port.PasswordHasher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * BCrypt adapter for the core {@link PasswordHasher} port. Passwords are only
 * ever stored and compared as BCrypt hashes.
 */
@Component
public class BCryptPasswordHasher implements PasswordHasher {

    private final PasswordEncoder passwordEncoder;

    public BCryptPasswordHasher(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder, "password encoder");
    }

    @Override
    public String hash(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String passwordHash) {
        return passwordHash != null
                && rawPassword != null
                && passwordEncoder.matches(rawPassword, passwordHash);
    }
}
