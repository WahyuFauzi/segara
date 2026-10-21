package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.AccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountJpaRepository extends JpaRepository<AccountEntity, UUID> {

    Optional<AccountEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    List<AccountEntity> findByTenantIdOrderByNameAsc(UUID tenantId);
}
