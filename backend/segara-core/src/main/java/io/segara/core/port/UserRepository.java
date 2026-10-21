package io.segara.core.port;

import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.identity.User;

import java.util.Optional;

public interface UserRepository {

    User save(User user);

    Optional<User> findById(TenantId tenantId, UserId userId);

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);
}
