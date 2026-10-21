package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.ReconciliationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReconciliationRunJpaRepository
        extends JpaRepository<ReconciliationRunEntity, UUID> {

    Optional<ReconciliationRunEntity> findByTenantIdAndId(UUID tenantId, UUID id);
}
