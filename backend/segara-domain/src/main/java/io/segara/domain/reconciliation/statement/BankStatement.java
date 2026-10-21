package io.segara.domain.reconciliation.statement;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * An immutable bank statement imported for one tenant account. The statement
 * has an opening balance and a list of signed transaction lines; its closing
 * balance is derived as {@code openingBalance + sum(lines)}.
 */
public final class BankStatement {

    private final StatementId id;
    private final TenantId tenantId;
    private final AccountId accountId;
    private final Asset asset;
    private final LocalDate periodStart;
    private final LocalDate periodEnd;
    private final Money openingBalance;
    private final StatementStatus status;
    private final String sourceFilename;
    private final Instant importedAt;
    private final List<StatementLine> lines;

    private BankStatement(
            StatementId id,
            TenantId tenantId,
            AccountId accountId,
            Asset asset,
            LocalDate periodStart,
            LocalDate periodEnd,
            Money openingBalance,
            StatementStatus status,
            String sourceFilename,
            Instant importedAt,
            List<StatementLine> lines) {
        this.id = Objects.requireNonNull(id, "statement id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.accountId = Objects.requireNonNull(accountId, "account id");
        this.asset = Objects.requireNonNull(asset, "asset");
        this.periodStart = Objects.requireNonNull(periodStart, "period start");
        this.periodEnd = Objects.requireNonNull(periodEnd, "period end");
        this.openingBalance = Objects.requireNonNull(openingBalance, "opening balance");
        this.status = Objects.requireNonNull(status, "statement status");
        this.importedAt = Objects.requireNonNull(importedAt, "imported at");
        this.sourceFilename = normalizeFilename(sourceFilename);

        if (periodStart.isAfter(periodEnd)) {
            throw new IllegalArgumentException("statement period start must not be after period end");
        }
        if (!openingBalance.asset().equals(asset)) {
            throw new IllegalArgumentException("opening balance asset must match statement asset");
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("a statement needs at least one line");
        }
        List<StatementLine> copy = List.copyOf(lines);
        for (StatementLine line : copy) {
            Objects.requireNonNull(line, "statement line");
            if (!line.amount().asset().equals(asset)) {
                throw new IllegalArgumentException(
                        "statement line asset must match statement asset: " + asset.code());
            }
            if (line.date().isBefore(periodStart) || line.date().isAfter(periodEnd)) {
                throw new IllegalArgumentException(
                        "statement line date " + line.date() + " is outside the statement period "
                                + periodStart + ".." + periodEnd);
            }
        }
        this.lines = copy;
    }

    public static BankStatement imported(
            TenantId tenantId,
            AccountId accountId,
            Asset asset,
            LocalDate periodStart,
            LocalDate periodEnd,
            Money openingBalance,
            String sourceFilename,
            Instant importedAt,
            List<StatementLine> lines) {
        return new BankStatement(
                StatementId.random(),
                tenantId,
                accountId,
                asset,
                periodStart,
                periodEnd,
                openingBalance,
                StatementStatus.IMPORTED,
                sourceFilename,
                importedAt,
                lines);
    }

    public static BankStatement restore(
            StatementId id,
            TenantId tenantId,
            AccountId accountId,
            Asset asset,
            LocalDate periodStart,
            LocalDate periodEnd,
            Money openingBalance,
            StatementStatus status,
            String sourceFilename,
            Instant importedAt,
            List<StatementLine> lines) {
        return new BankStatement(
                id,
                tenantId,
                accountId,
                asset,
                periodStart,
                periodEnd,
                openingBalance,
                status,
                sourceFilename,
                importedAt,
                lines);
    }

    private static String normalizeFilename(String sourceFilename) {
        if (sourceFilename == null || sourceFilename.isBlank()) {
            return null;
        }
        return sourceFilename.trim();
    }

    public StatementId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public AccountId accountId() {
        return accountId;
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

    public Money openingBalance() {
        return openingBalance;
    }

    public StatementStatus status() {
        return status;
    }

    public String sourceFilename() {
        return sourceFilename;
    }

    public Instant importedAt() {
        return importedAt;
    }

    public List<StatementLine> lines() {
        return lines;
    }

    public Money closingBalance() {
        Money total = lines.stream()
                .map(StatementLine::amount)
                .reduce(openingBalance, Money::add);
        return total;
    }

    public Money totalLineAmount() {
        return lines.stream()
                .map(StatementLine::amount)
                .reduce(Money.zero(asset), Money::add);
    }
}
