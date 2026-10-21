package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.UserEntity;
import io.segara.app.persistence.repository.UserJpaRepository;
import io.segara.core.port.UserRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.identity.User;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class UserPersistenceAdapter implements UserRepository {

    private final UserJpaRepository repository;

    public UserPersistenceAdapter(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public User save(User user) {
        return repository.save(UserEntity.from(user)).toDomain();
    }

    @Override
    public Optional<User> findById(TenantId tenantId, UserId userId) {
        return repository
                .findByTenantIdAndId(tenantId.value(), userId.value())
                .map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return repository.findByUsername(User.normalizeUsername(username))
                .map(UserEntity::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return repository.existsByUsername(User.normalizeUsername(username));
    }
}
