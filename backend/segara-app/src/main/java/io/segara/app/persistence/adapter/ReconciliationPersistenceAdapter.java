package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.ReconciliationRunEntity;
import io.segara.app.persistence.json.ReconciliationResultJson;
import io.segara.app.persistence.repository.ReconciliationRunJpaRepository;
import io.segara.core.port.ReconciliationRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.ReconciliationId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;
import io.segara.domain.reconciliation.ReconciliationResult;
import io.segara.domain.reconciliation.ReconciliationRun;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ReconciliationPersistenceAdapter implements ReconciliationRepository {

    private final ReconciliationRunJpaRepository repository;
    private final ReconciliationResultJson resultJson;

    public ReconciliationPersistenceAdapter(
            ReconciliationRunJpaRepository repository, ReconciliationResultJson resultJson) {
        this.repository = repository;
        this.resultJson = resultJson;
    }

    @Override
    public ReconciliationRun save(ReconciliationRun run) {
        ReconciliationResult result = run.result();
        ReconciliationRunEntity entity = ReconciliationRunEntity.create(
                run.id().value(),
                run.tenantId().value(),
                run.accountId().value(),
                run.statementId().value(),
                run.asset().code(),
                run.asset().scale(),
                run.periodStart(),
                run.periodEnd(),
                run.status(),
                result.matchedCount(),
                result.unmatchedStatementCount(),
                result.unmatchedLedgerCount(),
                result.breakCount(),
                result.ledgerClosingBalance().amount(),
                result.statementClosingBalance().amount(),
                result.balanced(),
                resultJson.write(result),
                run.createdAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public Optional<ReconciliationRun> findById(
            TenantId tenantId, ReconciliationId reconciliationId) {
        return repository
                .findByTenantIdAndId(tenantId.value(), reconciliationId.value())
                .map(this::toDomain);
    }

    private ReconciliationRun toDomain(ReconciliationRunEntity entity) {
        return ReconciliationRun.restore(
                new ReconciliationId(entity.getId()),
                new TenantId(entity.getTenantId()),
                new AccountId(entity.getAccountId()),
                new StatementId(entity.getStatementId()),
                new Asset(entity.getAssetCode(), entity.getAssetScale()),
                entity.getPeriodStart(),
                entity.getPeriodEnd(),
                entity.getStatus(),
                resultJson.read(entity.getResult()),
                entity.getCreatedAt());
    }
}
