package io.segara.domain.reconciliation;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.ReconciliationId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * The recorded outcome of reconciling one imported statement. The result is
 * stored with the run so breaks remain queryable after the fact.
 */
public final class ReconciliationRun {

    private final ReconciliationId id;
    private final TenantId tenantId;
    private final AccountId accountId;
    private final StatementId statementId;
    private final Asset asset;
    private final LocalDate periodStart;
    private final LocalDate periodEnd;
    private final ReconciliationStatus status;
    private final ReconciliationResult result;
    private final Instant createdAt;

    private ReconciliationRun(
            ReconciliationId id,
            TenantId tenantId,
            AccountId accountId,
            StatementId statementId,
            Asset asset,
            LocalDate periodStart,
            LocalDate periodEnd,
            ReconciliationStatus status,
            ReconciliationResult result,
            Instant createdAt) {
        this.id = Objects.requireNonNull(id, "reconciliation id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.accountId = Objects.requireNonNull(accountId, "account id");
        this.statementId = Objects.requireNonNull(statementId, "statement id");
        this.asset = Objects.requireNonNull(asset, "asset");
        this.periodStart = Objects.requireNonNull(periodStart, "period start");
        this.periodEnd = Objects.requireNonNull(periodEnd, "period end");
        this.status = Objects.requireNonNull(status, "reconciliation status");
        this.result = Objects.requireNonNull(result, "reconciliation result");
        this.createdAt = Objects.requireNonNull(createdAt, "created at");
        if (periodStart.isAfter(periodEnd)) {
            throw new IllegalArgumentException("reconciliation period start must not be after end");
        }
        if (!result.ledgerClosingBalance().asset().equals(asset)) {
            throw new IllegalArgumentException("result asset must match reconciliation asset");
        }
    }

    public static ReconciliationRun completed(
            TenantId tenantId,
            AccountId accountId,
            StatementId statementId,
            Asset asset,
            LocalDate periodStart,
            LocalDate periodEnd,
            ReconciliationResult result,
            Instant createdAt) {
        return new ReconciliationRun(
                ReconciliationId.random(),
                tenantId,
                accountId,
                statementId,
                asset,
                periodStart,
                periodEnd,
                ReconciliationStatus.COMPLETED,
                result,
                createdAt);
    }

    public static ReconciliationRun restore(
            ReconciliationId id,
            TenantId tenantId,
            AccountId accountId,
            StatementId statementId,
            Asset asset,
            LocalDate periodStart,
            LocalDate periodEnd,
            ReconciliationStatus status,
            ReconciliationResult result,
            Instant createdAt) {
        return new ReconciliationRun(
                id,
                tenantId,
                accountId,
                statementId,
                asset,
                periodStart,
                periodEnd,
                status,
                result,
                createdAt);
    }

    public ReconciliationId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public AccountId accountId() {
        return accountId;
    }

    public StatementId statementId() {
        return statementId;
    }

    public Asset asset() {
        return asset;
    }

    public LocalDate periodStart() {
        return periodStart;
    }

    public LocalDate periodEnd() {
        return periodEnd;
    }

    public ReconciliationStatus status() {
        return status;
    }

    public ReconciliationResult result() {
        return result;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
