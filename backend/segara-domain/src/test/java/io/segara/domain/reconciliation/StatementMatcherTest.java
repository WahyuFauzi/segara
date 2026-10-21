package io.segara.domain.reconciliation;

import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.StatementLine;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatementMatcherTest {

    private static final LocalDate DAY = LocalDate.parse("2026-10-05");

    private Money usd(String amount) {
        return Money.of(amount, Asset.USD);
    }

    private StatementLine statement(String reference, String amount) {
        return new StatementLine(DAY, reference, usd(amount), "statement line");
    }

    private LedgerPosting posting(String reference, String amount) {
        return new LedgerPosting("entry-" + reference, reference, DAY, usd(amount), "posting");
    }

    @Test
    void matchesByReferenceFirstThenAmountAndDate() {
        ReconciliationResult result = StatementMatcher.match(
                List.of(
                        statement("REF-1", "-100.00"),
                        statement("NO-REF", "25.00")),
                List.of(
                        posting("REF-1", "-100.00"),
                        posting("OTHER", "25.00")),
                usd("-75.00"),
                usd("-75.00"));

        assertEquals(2, result.matchedCount());
        assertEquals(0, result.unmatchedStatementCount());
        assertEquals(0, result.unmatchedLedgerCount());
        assertEquals(0, result.breakCount());
        assertTrue(result.balanced());
    }

    @Test
    void reportsUnmatchedLinesAndBalanceMismatch() {
        ReconciliationResult result = StatementMatcher.match(
                List.of(
                        statement("REF-1", "-100.00"),
                        statement("BANK-FEE", "-5.00")),
                List.of(
                        posting("REF-1", "-100.00"),
                        posting("INTEREST", "10.00")),
                usd("-90.00"),
                usd("-105.00"));

        assertEquals(1, result.matchedCount());
        assertEquals(1, result.unmatchedStatementCount());
        assertEquals("BANK-FEE", result.unmatchedStatementLines().get(0).reference());
        assertEquals(1, result.unmatchedLedgerCount());
        assertEquals("INTEREST", result.unmatchedLedgerPostings().get(0).reference());
        assertFalse(result.balanced());
        assertEquals(3, result.breakCount());
        assertTrue(result.breaks().stream().anyMatch(b ->
                b.type() == ReconciliationBreakType.UNMATCHED_STATEMENT));
        assertTrue(result.breaks().stream().anyMatch(b ->
                b.type() == ReconciliationBreakType.UNMATCHED_LEDGER));
        assertTrue(result.breaks().stream().anyMatch(b ->
                b.type() == ReconciliationBreakType.BALANCE_MISMATCH));
    }

    @Test
    void referenceMatchingIsOneToOneForDuplicateReferences() {
        ReconciliationResult result = StatementMatcher.match(
                List.of(
                        statement("DUP", "10.00"),
                        statement("DUP", "10.00")),
                List.of(
                        posting("DUP", "10.00"),
                        posting("DUP", "10.00"),
                        posting("DUP", "10.00")),
                usd("30.00"),
                usd("20.00"));

        assertEquals(2, result.matchedCount());
        assertEquals(1, result.unmatchedLedgerCount());
        assertFalse(result.balanced());
    }
}
