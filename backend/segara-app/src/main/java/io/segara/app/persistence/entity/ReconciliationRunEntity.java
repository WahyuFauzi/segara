package io.segara.app.persistence.entity;

import io.segara.domain.reconciliation.ReconciliationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_runs")
public class ReconciliationRunEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "statement_id", nullable = false)
    private UUID statementId;

    @Column(name = "asset_code", nullable = false, length = 16)
    private String assetCode;

    @Column(name = "asset_scale", nullable = false)
    private int assetScale;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ReconciliationStatus status;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "unmatched_statement_count", nullable = false)
    private int unmatchedStatementCount;

    @Column(name = "unmatched_ledger_count", nullable = false)
    private int unmatchedLedgerCount;

    @Column(name = "break_count", nullable = false)
    private int breakCount;

    @Column(name = "ledger_closing_balance", nullable = false, precision = 38, scale = 8)
    private BigDecimal ledgerClosingBalance;

    @Column(name = "statement_closing_balance", nullable = false, precision = 38, scale = 8)
    private BigDecimal statementClosingBalance;

    @Column(name = "balanced", nullable = false)
    private boolean balanced;

    @Column(name = "result", nullable = false, columnDefinition = "text")
    private String result;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReconciliationRunEntity() {
    }

    public static ReconciliationRunEntity create(
            UUID id,
            UUID tenantId,
            UUID accountId,
            UUID statementId,
            String assetCode,
            int assetScale,
            LocalDate periodStart,
            LocalDate periodEnd,
            ReconciliationStatus status,
            int matchedCount,
            int unmatchedStatementCount,
            int unmatchedLedgerCount,
            int breakCount,
            BigDecimal ledgerClosingBalance,
            BigDecimal statementClosingBalance,
            boolean balanced,
            String result,
            Instant createdAt) {
        ReconciliationRunEntity entity = new ReconciliationRunEntity();
        entity.id = id;
        entity.tenantId = tenantId;
        entity.accountId = accountId;
        entity.statementId = statementId;
        entity.assetCode = assetCode;
        entity.assetScale = assetScale;
        entity.periodStart = periodStart;
        entity.periodEnd = periodEnd;
        entity.status = status;
        entity.matchedCount = matchedCount;
        entity.unmatchedStatementCount = unmatchedStatementCount;
        entity.unmatchedLedgerCount = unmatchedLedgerCount;
        entity.breakCount = breakCount;
        entity.ledgerClosingBalance = ledgerClosingBalance;
        entity.statementClosingBalance = statementClosingBalance;
        entity.balanced = balanced;
        entity.result = result;
        entity.createdAt = createdAt;
        return entity;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getStatementId() {
        return statementId;
    }

    public String getAssetCode() {
        return assetCode;
    }

    public int getAssetScale() {
        return assetScale;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public ReconciliationStatus getStatus() {
        return status;
    }

    public String getResult() {
        return result;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
