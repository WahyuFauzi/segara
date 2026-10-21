package io.segara.domain.reconciliation;

import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.StatementLine;

import java.util.List;
import java.util.Objects;

/**
 * Outcome of matching one statement against ledger postings. A result can be
 * balanced but still contain line-level exceptions, and vice versa.
 */
public record ReconciliationResult(
        int matchedCount,
        List<StatementLine> unmatchedStatementLines,
        List<LedgerPosting> unmatchedLedgerPostings,
        List<ReconciliationBreak> breaks,
        Money ledgerClosingBalance,
        Money statementClosingBalance) {

    public ReconciliationResult {
        if (matchedCount < 0) {
            throw new IllegalArgumentException("matched count must not be negative");
        }
        unmatchedStatementLines = List.copyOf(
                Objects.requireNonNull(unmatchedStatementLines, "unmatched statement lines"));
        unmatchedLedgerPostings = List.copyOf(
                Objects.requireNonNull(unmatchedLedgerPostings, "unmatched ledger postings"));
        breaks = List.copyOf(Objects.requireNonNull(breaks, "reconciliation breaks"));
        Objects.requireNonNull(ledgerClosingBalance, "ledger closing balance");
        Objects.requireNonNull(statementClosingBalance, "statement closing balance");
        if (!ledgerClosingBalance.asset().equals(statementClosingBalance.asset())) {
            throw new IllegalArgumentException(
                    "closing balances must use the same asset");
        }
    }

    public int unmatchedStatementCount() {
        return unmatchedStatementLines.size();
    }

    public int unmatchedLedgerCount() {
        return unmatchedLedgerPostings.size();
    }

    public int breakCount() {
        return breaks.size();
    }

    public boolean balanced() {
        return ledgerClosingBalance.equals(statementClosingBalance);
    }
}
