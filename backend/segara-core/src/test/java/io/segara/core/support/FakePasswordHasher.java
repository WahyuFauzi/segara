package io.segara.core.support;

import io.segara.core.port.PasswordHasher;

public class FakePasswordHasher implements PasswordHasher {

    public static final String PREFIX = "{fake}";

    @Override
    public String hash(String rawPassword) {
        return PREFIX + rawPassword;
    }

    @Override
    public boolean matches(String rawPassword, String passwordHash) {
        return passwordHash != null && passwordHash.equals(PREFIX + rawPassword);
    }
}
