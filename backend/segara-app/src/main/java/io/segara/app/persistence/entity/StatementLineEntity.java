package io.segara.app.persistence.entity;

import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.StatementLine;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "statement_lines")
public class StatementLineEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_id", nullable = false)
    private BankStatementEntity statement;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "line_index", nullable = false)
    private int lineIndex;

    @Column(name = "line_date", nullable = false)
    private LocalDate lineDate;

    @Column(name = "reference", length = 255)
    private String reference;

    @Column(name = "amount", nullable = false, precision = 38, scale = 8)
    private BigDecimal amount;

    @Column(name = "asset_code", nullable = false, length = 16)
    private String assetCode;

    @Column(name = "asset_scale", nullable = false)
    private int assetScale;

    @Column(name = "description", length = 1024)
    private String description;

    protected StatementLineEntity() {
    }

    public static StatementLineEntity from(
            BankStatementEntity statement, StatementLine line, int lineIndex) {
        StatementLineEntity entity = new StatementLineEntity();
        entity.id = UUID.randomUUID();
        entity.statement = statement;
        entity.tenantId = statement.getTenantId();
        entity.lineIndex = lineIndex;
        entity.lineDate = line.date();
        entity.reference = line.reference();
        entity.amount = line.amount().amount();
        entity.assetCode = line.amount().asset().code();
        entity.assetScale = line.amount().asset().scale();
        entity.description = line.description();
        return entity;
    }

    public StatementLine toDomain() {
        return new StatementLine(
                lineDate,
                reference,
                Money.of(amount, new Asset(assetCode, assetScale)),
                description);
    }
}
