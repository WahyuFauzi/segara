package io.segara.core.support;

import io.segara.core.port.UserRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.identity.User;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryUserRepository implements UserRepository {

    private final Map<UserId, User> users = new LinkedHashMap<>();

    @Override
    public User save(User user) {
        users.put(user.id(), user);
        return user;
    }

    @Override
    public Optional<User> findById(TenantId tenantId, UserId userId) {
        return Optional.ofNullable(users.get(userId))
                .filter(user -> user.tenantId().equals(tenantId));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        String normalized = User.normalizeUsername(username);
        return users.values().stream()
                .filter(user -> user.username().equals(normalized))
                .findFirst();
    }

    @Override
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }
}
