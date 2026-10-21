package io.segara.core.port;

/**
 * Hashes and verifies passwords. Implementations live in the application layer
 * so the domain and core stay free of framework-specific crypto.
 */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String passwordHash);
}
