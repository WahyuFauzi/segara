package io.segara.app.web;

import io.segara.core.port.AuthPrincipal;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.UnauthorizedException;
import io.segara.domain.identity.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resolves the caller from the authenticated security context. There is no
 * header-based fallback: tenant, user and role always come from the validated
 * JWT principal.
 */
@Component
public class RequestIdentityResolver {

    public AuthPrincipal principal() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new UnauthorizedException("authentication required");
        }
        return principal;
    }

    public TenantId tenantId() {
        return principal().tenantId();
    }

    public UserId userId() {
        return principal().userId();
    }

    public Role role() {
        return principal().role();
    }
}
