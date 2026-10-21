package io.segara.domain.reconciliation;

import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.StatementLine;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReconciliationResultTest {

    private static final LocalDate DATE = LocalDate.parse("2026-10-19");

    private static StatementLine statementLine(String reference) {
        return new StatementLine(DATE, reference, Money.of("10.00", Asset.USD), "line");
    }

    private static LedgerPosting posting(String reference) {
        return new LedgerPosting("entry-1", reference, DATE, Money.of("10.00", Asset.USD), "posting");
    }

    private static ReconciliationBreak breakOf(String reference) {
        return new ReconciliationBreak(
                ReconciliationBreakType.UNMATCHED_STATEMENT,
                reference,
                DATE,
                Money.of("10.00", Asset.USD),
                "not matched");
    }

    @Test
    void exposesCountsAndBalanceComparison() {
        ReconciliationResult result = new ReconciliationResult(
                1,
                List.of(statementLine("S-1"), statementLine("S-2")),
                List.of(posting("L-1")),
                List.of(breakOf("S-1"), breakOf("S-2"), breakOf("L-1")),
                Money.of("100.00", Asset.USD),
                Money.of("100.00", Asset.USD));

        assertEquals(1, result.matchedCount());
        assertEquals(2, result.unmatchedStatementCount());
        assertEquals(1, result.unmatchedLedgerCount());
        assertEquals(3, result.breakCount());
        assertTrue(result.balanced());
    }

    @Test
    void detectsAnUnbalancedClosingBalance() {
        ReconciliationResult result = new ReconciliationResult(
                0,
                List.of(),
                List.of(),
                List.of(),
                Money.of("100.00", Asset.USD),
                Money.of("90.00", Asset.USD));

        assertFalse(result.balanced());
    }

    @Test
    void copiesCollectionsDefensively() {
        List<StatementLine> statements = new ArrayList<>();
        statements.add(statementLine("S-1"));
        List<LedgerPosting> postings = new ArrayList<>();
        postings.add(posting("L-1"));
        List<ReconciliationBreak> breaks = new ArrayList<>();
        breaks.add(breakOf("S-1"));

        ReconciliationResult result = new ReconciliationResult(
                0,
                statements,
                postings,
                breaks,
                Money.zero(Asset.USD),
                Money.zero(Asset.USD));

        statements.clear();
        postings.clear();
        breaks.clear();

        assertEquals(1, result.unmatchedStatementCount());
        assertEquals(1, result.unmatchedLedgerCount());
        assertEquals(1, result.breakCount());
        assertThrows(UnsupportedOperationException.class,
                () -> result.breaks().add(breakOf("S-2")));
    }

    @Test
    void rejectsNegativeMatchedCountsAndMissingCollections() {
        assertThrows(IllegalArgumentException.class, () -> new ReconciliationResult(
                -1, List.of(), List.of(), List.of(),
                Money.zero(Asset.USD), Money.zero(Asset.USD)));
        assertThrows(NullPointerException.class, () -> new ReconciliationResult(
                0, null, List.of(), List.of(),
                Money.zero(Asset.USD), Money.zero(Asset.USD)));
        assertThrows(NullPointerException.class, () -> new ReconciliationResult(
                0, List.of(), null, List.of(),
                Money.zero(Asset.USD), Money.zero(Asset.USD)));
        assertThrows(NullPointerException.class, () -> new ReconciliationResult(
                0, List.of(), List.of(), null,
                Money.zero(Asset.USD), Money.zero(Asset.USD)));
    }

    @Test
    void requiresClosingBalancesInTheSameAsset() {
        assertThrows(IllegalArgumentException.class, () -> new ReconciliationResult(
                0, List.of(), List.of(), List.of(),
                Money.zero(Asset.USD), Money.zero(Asset.EUR)));
        assertThrows(NullPointerException.class, () -> new ReconciliationResult(
                0, List.of(), List.of(), List.of(), null, Money.zero(Asset.USD)));
        assertThrows(NullPointerException.class, () -> new ReconciliationResult(
                0, List.of(), List.of(), List.of(), Money.zero(Asset.USD), null));
    }
}
