package io.segara.core.port;

import io.segara.domain.common.ReconciliationId;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.ReconciliationRun;

import java.util.Optional;

public interface ReconciliationRepository {

    ReconciliationRun save(ReconciliationRun run);

    Optional<ReconciliationRun> findById(TenantId tenantId, ReconciliationId reconciliationId);
}
