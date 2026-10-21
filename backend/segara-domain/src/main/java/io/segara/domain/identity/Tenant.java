package io.segara.domain.identity;

import io.segara.domain.common.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * Minimal tenant aggregate. Every account, payment and user belongs to exactly
 * one tenant.
 */
public final class Tenant {

    private final TenantId id;
    private final String name;
    private final Instant createdAt;

    private Tenant(TenantId id, String name, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "tenant id");
        this.name = requireName(name);
        this.createdAt = Objects.requireNonNull(createdAt, "created at");
    }

    public static Tenant create(String name, Instant createdAt) {
        return new Tenant(TenantId.random(), name, createdAt);
    }

    public static Tenant restore(TenantId id, String name, Instant createdAt) {
        return new Tenant(id, name, createdAt);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tenant name must not be blank");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 255) {
            throw new IllegalArgumentException("tenant name must be at most 255 characters");
        }
        return trimmed;
    }

    public TenantId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
