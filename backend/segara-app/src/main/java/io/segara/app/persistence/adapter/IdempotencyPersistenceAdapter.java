package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.IdempotencyKeyEntity;
import io.segara.app.persistence.repository.IdempotencyKeyJpaRepository;
import io.segara.core.port.IdempotencyStore;
import io.segara.core.port.StoredIdempotency;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.ConcurrentIdempotencyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class IdempotencyPersistenceAdapter implements IdempotencyStore {

    private final IdempotencyKeyJpaRepository repository;

    public IdempotencyPersistenceAdapter(IdempotencyKeyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<StoredIdempotency> find(TenantId tenantId, String idempotencyKey) {
        return repository
                .findByTenantIdAndIdempotencyKey(tenantId.value(), idempotencyKey)
                .map(IdempotencyKeyEntity::toDomain);
    }

    @Override
    public StoredIdempotency save(StoredIdempotency stored) {
        try {
            return repository.saveAndFlush(IdempotencyKeyEntity.from(stored)).toDomain();
        } catch (DataIntegrityViolationException ex) {
            throw new ConcurrentIdempotencyException(
                    "another request already persisted this idempotency key");
        }
    }
}
