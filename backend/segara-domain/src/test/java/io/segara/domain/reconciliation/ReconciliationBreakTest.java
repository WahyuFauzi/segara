package io.segara.domain.reconciliation;

import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReconciliationBreakTest {

    private static final LocalDate DATE = LocalDate.parse("2026-10-19");

    @Test
    void normalizesOptionalFields() {
        ReconciliationBreak breakOf = new ReconciliationBreak(
                ReconciliationBreakType.BALANCE_MISMATCH,
                "   ",
                null,
                Money.of("1.00", Asset.USD),
                "  balances differ  ");

        assertEquals(ReconciliationBreakType.BALANCE_MISMATCH, breakOf.type());
        assertNull(breakOf.reference());
        assertNull(breakOf.date());
        assertEquals("balances differ", breakOf.details());
    }

    @Test
    void keepsReferenceAndDateWhenPresent() {
        ReconciliationBreak breakOf = new ReconciliationBreak(
                ReconciliationBreakType.UNMATCHED_LEDGER,
                " PAY-1 ",
                DATE,
                Money.of("-10.00", Asset.USD),
                "missing from statement");

        assertEquals(" PAY-1 ", breakOf.reference());
        assertEquals(DATE, breakOf.date());
        assertEquals(Money.of("-10.00", Asset.USD), breakOf.amount());
    }

    @Test
    void requiresTypeAndNonBlankDetails() {
        assertThrows(NullPointerException.class, () -> new ReconciliationBreak(
                null, "R", DATE, Money.zero(Asset.USD), "details"));
        assertThrows(NullPointerException.class, () -> new ReconciliationBreak(
                ReconciliationBreakType.UNMATCHED_STATEMENT, "R", DATE, null, null));
        assertThrows(IllegalArgumentException.class, () -> new ReconciliationBreak(
                ReconciliationBreakType.UNMATCHED_STATEMENT, "R", DATE, null, "   "));
    }
}
