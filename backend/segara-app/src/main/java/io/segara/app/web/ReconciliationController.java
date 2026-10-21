package io.segara.app.web;

import io.segara.app.web.dto.ReconciliationResponse;
import io.segara.core.usecase.reconciliation.GetReconciliation;
import io.segara.core.usecase.reconciliation.ReconcileStatement;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.ReconciliationId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/v1/reconciliations")
public class ReconciliationController {

    private final ReconcileStatement reconcileStatement;
    private final GetReconciliation getReconciliation;
    private final RequestIdentityResolver identity;

    public ReconciliationController(
            ReconcileStatement reconcileStatement,
            GetReconciliation getReconciliation,
            RequestIdentityResolver identity) {
        this.reconcileStatement = reconcileStatement;
        this.getReconciliation = getReconciliation;
        this.identity = identity;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CHECKER', 'ADMIN')")
    public ReconciliationResponse run(
            @Valid @RequestBody RunReconciliationRequest request) {
        validate(request);
        TenantId tenantId = identity.tenantId();
        if (request.statementId() != null) {
            return ReconciliationResponse.from(reconcileStatement.execute(
                    tenantId, new StatementId(request.statementId())));
        }
        return ReconciliationResponse.from(reconcileStatement.execute(
                tenantId,
                new AccountId(request.accountId()),
                request.periodStart(),
                request.periodEnd()));
    }

    @GetMapping("/{reconciliationId}")
    public ReconciliationResponse get(@PathVariable String reconciliationId) {
        return ReconciliationResponse.from(getReconciliation.execute(
                identity.tenantId(), ReconciliationId.of(reconciliationId)));
    }

    /**
     * Run by statement id, or by account + statement period. Supplying both is
     * rejected so the selected statement is unambiguous.
     */
    public record RunReconciliationRequest(
            UUID statementId,
            UUID accountId,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodStart,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodEnd) {
    }

    private static void validate(RunReconciliationRequest request) {
        boolean accountMode =
                request.accountId() != null
                        && request.periodStart() != null
                        && request.periodEnd() != null;
        boolean anyAccountField = request.accountId() != null
                || request.periodStart() != null
                || request.periodEnd() != null;
        if (request.statementId() != null && anyAccountField) {
            throw new IllegalArgumentException(
                    "provide either statementId or accountId with periodStart and periodEnd");
        }
        if (request.statementId() == null && !accountMode) {
            throw new IllegalArgumentException(anyAccountField
                    ? "account mode requires accountId, periodStart and periodEnd"
                    : "statementId or accountId with a period is required");
        }
        if (request.periodStart() != null
                && request.periodEnd() != null
                && request.periodStart().isAfter(request.periodEnd())) {
            throw new IllegalArgumentException("periodStart must not be after periodEnd");
        }
    }
}
