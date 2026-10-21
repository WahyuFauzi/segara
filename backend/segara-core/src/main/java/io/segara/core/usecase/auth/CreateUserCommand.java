package io.segara.core.usecase.auth;

import io.segara.domain.common.TenantId;
import io.segara.domain.identity.Role;

public record CreateUserCommand(
        TenantId tenantId,
        String username,
        String password,
        Role role) {
}
