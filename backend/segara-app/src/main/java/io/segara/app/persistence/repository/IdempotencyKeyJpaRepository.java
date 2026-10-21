package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.IdempotencyKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyKeyJpaRepository extends JpaRepository<IdempotencyKeyEntity, UUID> {

    Optional<IdempotencyKeyEntity> findByTenantIdAndIdempotencyKey(
            UUID tenantId, String idempotencyKey);
}
