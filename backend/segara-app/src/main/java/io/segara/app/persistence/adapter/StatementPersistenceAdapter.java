package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.BankStatementEntity;
import io.segara.app.persistence.repository.BankStatementJpaRepository;
import io.segara.core.port.StatementRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.statement.BankStatement;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Component
public class StatementPersistenceAdapter implements StatementRepository {

    private final BankStatementJpaRepository repository;

    public StatementPersistenceAdapter(BankStatementJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public BankStatement save(BankStatement statement) {
        return repository.save(BankStatementEntity.from(statement)).toDomain();
    }

    @Override
    public Optional<BankStatement> findById(TenantId tenantId, StatementId statementId) {
        return repository
                .findByTenantIdAndId(tenantId.value(), statementId.value())
                .map(BankStatementEntity::toDomain);
    }

    @Override
    public Optional<BankStatement> findByAccountAndPeriod(
            TenantId tenantId,
            AccountId accountId,
            LocalDate periodStart,
            LocalDate periodEnd) {
        return repository
                .findFirstByTenantIdAndAccountIdAndPeriodStartAndPeriodEndOrderByImportedAtDesc(
                        tenantId.value(), accountId.value(), periodStart, periodEnd)
                .map(BankStatementEntity::toDomain);
    }

    @Override
    public List<BankStatement> findAll(TenantId tenantId) {
        return repository.findByTenantIdOrderByImportedAtDesc(tenantId.value()).stream()
                .map(BankStatementEntity::toDomain)
                .toList();
    }
}
