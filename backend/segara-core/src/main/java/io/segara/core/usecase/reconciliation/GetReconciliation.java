package io.segara.core.usecase.reconciliation;

import io.segara.core.port.ReconciliationRepository;
import io.segara.domain.common.ReconciliationId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.reconciliation.ReconciliationRun;

import java.util.Objects;

public class GetReconciliation {

    private final ReconciliationRepository reconciliations;

    public GetReconciliation(ReconciliationRepository reconciliations) {
        this.reconciliations = Objects.requireNonNull(
                reconciliations, "reconciliation repository");
    }

    public ReconciliationRun execute(TenantId tenantId, ReconciliationId reconciliationId) {
        return reconciliations.findById(tenantId, reconciliationId)
                .orElseThrow(() -> NotFoundException.of("reconciliation", reconciliationId));
    }
}
