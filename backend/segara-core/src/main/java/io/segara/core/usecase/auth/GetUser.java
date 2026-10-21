package io.segara.core.usecase.auth;

import io.segara.core.port.UserRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.identity.User;

import java.util.Objects;

public class GetUser {

    private final UserRepository users;

    public GetUser(UserRepository users) {
        this.users = Objects.requireNonNull(users, "user repository");
    }

    public User execute(TenantId tenantId, UserId userId) {
        return users.findById(tenantId, userId)
                .orElseThrow(() -> NotFoundException.of("user", userId));
    }
}
