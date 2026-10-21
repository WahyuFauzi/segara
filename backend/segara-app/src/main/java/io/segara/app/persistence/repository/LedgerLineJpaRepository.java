package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.LedgerLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LedgerLineJpaRepository extends JpaRepository<LedgerLineEntity, UUID> {

    List<LedgerLineEntity> findByTenantIdAndAccountId(UUID tenantId, UUID accountId);
}
