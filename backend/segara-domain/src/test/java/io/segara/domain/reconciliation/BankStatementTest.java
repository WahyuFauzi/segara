package io.segara.domain.reconciliation;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.BankStatement;
import io.segara.domain.reconciliation.statement.StatementLine;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BankStatementTest {

    private static final TenantId TENANT = TenantId.random();
    private static final AccountId ACCOUNT = AccountId.random();
    private static final LocalDate START = LocalDate.parse("2026-10-01");
    private static final LocalDate END = LocalDate.parse("2026-10-31");

    private StatementLine line(String date, String reference, String amount) {
        return new StatementLine(
                LocalDate.parse(date),
                reference,
                Money.of(amount, Asset.USD),
                "line " + reference);
    }

    @Test
    void derivesClosingBalanceFromOpeningAndLines() {
        BankStatement statement = BankStatement.imported(
                TENANT,
                ACCOUNT,
                Asset.USD,
                START,
                END,
                Money.of("500.00", Asset.USD),
                "october.csv",
                Instant.parse("2026-10-31T12:00:00Z"),
                List.of(
                        line("2026-10-02", "IN-1", "100.00"),
                        line("2026-10-03", "OUT-1", "-40.00")));

        assertEquals(Money.of("560.00", Asset.USD), statement.closingBalance());
        assertEquals(Money.of("60.00", Asset.USD), statement.totalLineAmount());
        assertEquals(2, statement.lines().size());
    }

    @Test
    void rejectsLinesOutsideThePeriod() {
        assertThrows(IllegalArgumentException.class, () -> BankStatement.imported(
                TENANT,
                ACCOUNT,
                Asset.USD,
                START,
                END,
                Money.zero(Asset.USD),
                null,
                Instant.now(),
                List.of(line("2026-11-01", "LATE", "10.00"))));
    }

    @Test
    void rejectsAssetMismatchAndZeroAmounts() {
        StatementLine eur = new StatementLine(
                START.plusDays(1),
                "EUR-1",
                Money.of("10.00", Asset.EUR),
                "euro line");
        assertThrows(IllegalArgumentException.class, () -> BankStatement.imported(
                TENANT,
                ACCOUNT,
                Asset.USD,
                START,
                END,
                Money.zero(Asset.USD),
                null,
                Instant.now(),
                List.of(eur)));

        assertThrows(IllegalArgumentException.class, () -> new StatementLine(
                START,
                "ZERO",
                Money.zero(Asset.USD),
                "zero"));
    }
}
