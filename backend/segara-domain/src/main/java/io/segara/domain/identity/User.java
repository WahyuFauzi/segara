package io.segara.domain.identity;

import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A tenant-scoped user that can authenticate and act with a single {@link Role}.
 *
 * <p>The domain only ever holds a password hash; plaintext passwords never reach
 * this type. Usernames are case-insensitive and stored normalized (trimmed,
 * lower-cased).
 */
public final class User {

    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("[a-z0-9][a-z0-9._-]{2,63}");

    private final UserId id;
    private final TenantId tenantId;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final boolean active;
    private final Instant createdAt;
    private final Instant updatedAt;

    private User(
            UserId id,
            TenantId tenantId,
            String username,
            String passwordHash,
            Role role,
            boolean active,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "user id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.username = requireUsername(username);
        this.passwordHash = requirePasswordHash(passwordHash);
        this.role = Objects.requireNonNull(role, "role");
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "created at");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updated at");
    }

    public static User create(
            TenantId tenantId,
            String username,
            String passwordHash,
            Role role,
            Instant createdAt) {
        return new User(
                UserId.random(),
                tenantId,
                username,
                passwordHash,
                role,
                true,
                createdAt,
                createdAt);
    }

    public static User restore(
            UserId id,
            TenantId tenantId,
            String username,
            String passwordHash,
            Role role,
            boolean active,
            Instant createdAt,
            Instant updatedAt) {
        return new User(
                id,
                tenantId,
                username,
                passwordHash,
                role,
                active,
                createdAt,
                updatedAt);
    }

    /**
     * Normalized form used for lookups: trimmed and lower-cased.
     */
    public static String normalizeUsername(String username) {
        return username == null ? null : username.trim().toLowerCase(Locale.ROOT);
    }

    private static String requireUsername(String username) {
        String normalized = normalizeUsername(username);
        if (normalized == null || normalized.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        if (!USERNAME_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "username must be 3-64 characters of letters, digits, '.', '_' or '-'");
        }
        return normalized;
    }

    private static String requirePasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("password hash must not be blank");
        }
        return passwordHash;
    }

    public UserId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public String username() {
        return username;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public Role role() {
        return role;
    }

    public boolean active() {
        return active;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
