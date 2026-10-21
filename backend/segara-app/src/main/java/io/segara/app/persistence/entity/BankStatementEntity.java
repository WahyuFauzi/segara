package io.segara.app.persistence.entity;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.BankStatement;
import io.segara.domain.reconciliation.statement.StatementLine;
import io.segara.domain.reconciliation.statement.StatementStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "bank_statements")
public class BankStatementEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "asset_code", nullable = false, length = 16)
    private String assetCode;

    @Column(name = "asset_scale", nullable = false)
    private int assetScale;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "opening_balance", nullable = false, precision = 38, scale = 8)
    private java.math.BigDecimal openingBalance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private StatementStatus status;

    @Column(name = "source_filename", length = 255)
    private String sourceFilename;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    @OneToMany(
            mappedBy = "statement",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.EAGER)
    @OrderBy("lineIndex ASC")
    private List<StatementLineEntity> lines = new ArrayList<>();

    protected BankStatementEntity() {
    }

    public static BankStatementEntity from(BankStatement statement) {
        BankStatementEntity entity = new BankStatementEntity();
        entity.id = statement.id().value();
        entity.tenantId = statement.tenantId().value();
        entity.accountId = statement.accountId().value();
        entity.assetCode = statement.asset().code();
        entity.assetScale = statement.asset().scale();
        entity.periodStart = statement.periodStart();
        entity.periodEnd = statement.periodEnd();
        entity.openingBalance = statement.openingBalance().amount();
        entity.status = statement.status();
        entity.sourceFilename = statement.sourceFilename();
        entity.importedAt = statement.importedAt();
        for (int index = 0; index < statement.lines().size(); index++) {
            entity.lines.add(StatementLineEntity.from(entity, statement.lines().get(index), index));
        }
        return entity;
    }

    public BankStatement toDomain() {
        List<StatementLine> mapped = lines.stream()
                .map(StatementLineEntity::toDomain)
                .toList();
        Asset asset = new Asset(assetCode, assetScale);
        return BankStatement.restore(
                new StatementId(id),
                new TenantId(tenantId),
                new AccountId(accountId),
                asset,
                periodStart,
                periodEnd,
                Money.of(openingBalance, asset),
                status,
                sourceFilename,
                importedAt,
                mapped);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }
}
