package io.segara.domain.ledger;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.UnbalancedEntryException;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JournalEntryTest {

    private static final TenantId TENANT = TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final AccountId CASH = AccountId.random();
    private static final AccountId EQUITY = AccountId.random();

    @Test
    void acceptsABalancedEntry() {
        JournalEntry entry = JournalEntry.post(
                TENANT,
                "Opening balance",
                "OB-1",
                Instant.parse("2026-10-19T00:00:00Z"),
                List.of(
                        new LedgerLine(CASH, Money.of("1000.00", Asset.USD)),
                        new LedgerLine(EQUITY, Money.of("-1000.00", Asset.USD))));

        assertEquals(2, entry.lines().size());
        assertEquals("Opening balance", entry.description());
    }

    @Test
    void rejectsAnUnbalancedEntry() {
        assertThrows(UnbalancedEntryException.class, () -> JournalEntry.post(
                TENANT,
                "Broken",
                null,
                Instant.now(),
                List.of(
                        new LedgerLine(CASH, Money.of("1000.00", Asset.USD)),
                        new LedgerLine(EQUITY, Money.of("-999.00", Asset.USD)))));
    }

    @Test
    void balancesEachAssetIndependently() {
        JournalEntry entry = JournalEntry.post(
                TENANT,
                "FX funding",
                null,
                Instant.now(),
                List.of(
                        new LedgerLine(CASH, Money.of("100.00", Asset.USD)),
                        new LedgerLine(EQUITY, Money.of("-100.00", Asset.USD)),
                        new LedgerLine(CASH, Money.of("500", Asset.JPY)),
                        new LedgerLine(EQUITY, Money.of("-500", Asset.JPY))));

        assertEquals(4, entry.lines().size());
    }

    @Test
    void rejectsZeroValuedLines() {
        assertThrows(IllegalArgumentException.class,
                () -> new LedgerLine(CASH, Money.zero(Asset.USD)));
    }

    @Test
    void requiresAtLeastTwoLines() {
        assertThrows(IllegalArgumentException.class, () -> JournalEntry.post(
                TENANT,
                "Single line",
                null,
                Instant.now(),
                List.of(new LedgerLine(CASH, Money.of("1.00", Asset.USD)))));
    }

    @Test
    void exposesAnImmutableLineList() {
        JournalEntry entry = JournalEntry.post(
                TENANT,
                "Opening balance",
                null,
                Instant.now(),
                List.of(
                        new LedgerLine(CASH, Money.of("1.00", Asset.USD)),
                        new LedgerLine(EQUITY, Money.of("-1.00", Asset.USD))));

        assertThrows(UnsupportedOperationException.class,
                () -> entry.lines().add(new LedgerLine(CASH, Money.of("1.00", Asset.USD))));
    }
}
