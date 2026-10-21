package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.BankStatementEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BankStatementJpaRepository extends JpaRepository<BankStatementEntity, UUID> {

    @EntityGraph(attributePaths = "lines")
    Optional<BankStatementEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    @EntityGraph(attributePaths = "lines")
    Optional<BankStatementEntity> findFirstByTenantIdAndAccountIdAndPeriodStartAndPeriodEndOrderByImportedAtDesc(
            UUID tenantId, UUID accountId, LocalDate periodStart, LocalDate periodEnd);

    @EntityGraph(attributePaths = "lines")
    List<BankStatementEntity> findByTenantIdOrderByImportedAtDesc(UUID tenantId);
}
