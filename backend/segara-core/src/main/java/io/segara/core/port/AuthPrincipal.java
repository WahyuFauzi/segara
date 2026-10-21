package io.segara.core.port;

import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.identity.Role;

import java.util.Objects;

/**
 * Authenticated identity carried by a validated access token. Tenant scoping
 * and role checks derive from this value, never from request headers.
 */
public record AuthPrincipal(TenantId tenantId, UserId userId, Role role) {

    public AuthPrincipal {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(userId, "user id");
        Objects.requireNonNull(role, "role");
    }
}
