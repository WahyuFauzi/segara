package io.segara.core.support;

import io.segara.core.port.ReconciliationRepository;
import io.segara.domain.common.ReconciliationId;
import io.segara.domain.common.TenantId;
import io.segara.domain.reconciliation.ReconciliationRun;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryReconciliationRepository implements ReconciliationRepository {

    private final Map<ReconciliationId, ReconciliationRun> runs = new LinkedHashMap<>();

    @Override
    public ReconciliationRun save(ReconciliationRun run) {
        runs.put(run.id(), run);
        return run;
    }

    @Override
    public Optional<ReconciliationRun> findById(
            TenantId tenantId, ReconciliationId reconciliationId) {
        return Optional.ofNullable(runs.get(reconciliationId))
                .filter(run -> run.tenantId().equals(tenantId));
    }

    public int size() {
        return runs.size();
    }
}
