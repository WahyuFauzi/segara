package io.segara.app.persistence.entity;

import io.segara.domain.common.AccountId;
import io.segara.domain.ledger.LedgerLine;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "ledger_lines")
public class LedgerLineEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false)
    private JournalEntryEntity journalEntry;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "amount", nullable = false, precision = 38, scale = 8)
    private BigDecimal amount;

    @Column(name = "asset_code", nullable = false, length = 16)
    private String assetCode;

    @Column(name = "asset_scale", nullable = false)
    private int assetScale;

    @Column(name = "line_index", nullable = false)
    private int lineIndex;

    protected LedgerLineEntity() {
    }

    public static LedgerLineEntity from(
            JournalEntryEntity journalEntry, LedgerLine line, int lineIndex) {
        LedgerLineEntity entity = new LedgerLineEntity();
        entity.id = UUID.randomUUID();
        entity.journalEntry = journalEntry;
        entity.tenantId = journalEntry.getTenantId();
        entity.accountId = line.accountId().value();
        entity.amount = line.amount().amount();
        entity.assetCode = line.amount().asset().code();
        entity.assetScale = line.amount().asset().scale();
        entity.lineIndex = lineIndex;
        return entity;
    }

    public LedgerLine toDomain() {
        return new LedgerLine(
                new AccountId(accountId),
                Money.of(amount, new Asset(assetCode, assetScale)));
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getAssetCode() {
        return assetCode;
    }

    public int getAssetScale() {
        return assetScale;
    }
}
