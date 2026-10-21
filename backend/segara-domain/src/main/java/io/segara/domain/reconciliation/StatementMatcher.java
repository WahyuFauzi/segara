package io.segara.domain.reconciliation;

import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.StatementLine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Deterministic, side-effect-free statement matching.
 *
 * <p>Matching runs in two levels:
 * <ol>
 *   <li>line-level: exact reference first, then exact amount + date as a
 *       one-to-one fallback;</li>
 *   <li>balance-level: the derived ledger closing balance is compared with the
 *       statement closing balance.</li>
 * </ol>
 */
public final class StatementMatcher {

    private StatementMatcher() {
    }

    public static ReconciliationResult match(
            List<StatementLine> statementLines,
            List<LedgerPosting> ledgerPostings,
            Money ledgerClosingBalance,
            Money statementClosingBalance) {
        Objects.requireNonNull(statementLines, "statement lines");
        Objects.requireNonNull(ledgerPostings, "ledger postings");
        Objects.requireNonNull(ledgerClosingBalance, "ledger closing balance");
        Objects.requireNonNull(statementClosingBalance, "statement closing balance");

        List<StatementLine> statements = List.copyOf(statementLines);
        List<LedgerPosting> postings = List.copyOf(ledgerPostings);
        boolean[] usedPosting = new boolean[postings.size()];
        boolean[] matchedStatement = new boolean[statements.size()];

        int matchedCount = 0;

        // Level 1: exact reference. The first unmatched posting in repository
        // order wins, which keeps duplicate references deterministic.
        for (int i = 0; i < statements.size(); i++) {
            StatementLine statement = statements.get(i);
            if (!statement.hasReference()) {
                continue;
            }
            for (int j = 0; j < postings.size(); j++) {
                if (usedPosting[j]) {
                    continue;
                }
                LedgerPosting posting = postings.get(j);
                if (statement.reference().equals(posting.reference())) {
                    usedPosting[j] = true;
                    matchedStatement[i] = true;
                    matchedCount++;
                    break;
                }
            }
        }

        // Level 2: exact amount + date for the remaining one-to-one lines.
        for (int i = 0; i < statements.size(); i++) {
            if (matchedStatement[i]) {
                continue;
            }
            StatementLine statement = statements.get(i);
            for (int j = 0; j < postings.size(); j++) {
                if (usedPosting[j]) {
                    continue;
                }
                LedgerPosting posting = postings.get(j);
                if (statement.amount().equals(posting.amount())
                        && statement.date().equals(posting.date())) {
                    usedPosting[j] = true;
                    matchedStatement[i] = true;
                    matchedCount++;
                    break;
                }
            }
        }

        List<StatementLine> unmatchedStatement = new ArrayList<>();
        List<ReconciliationBreak> breaks = new ArrayList<>();
        for (int i = 0; i < statements.size(); i++) {
            if (!matchedStatement[i]) {
                StatementLine line = statements.get(i);
                unmatchedStatement.add(line);
                breaks.add(new ReconciliationBreak(
                        ReconciliationBreakType.UNMATCHED_STATEMENT,
                        line.reference(),
                        line.date(),
                        line.amount(),
                        "statement line was not found in the ledger"));
            }
        }

        List<LedgerPosting> unmatchedLedger = new ArrayList<>();
        for (int j = 0; j < postings.size(); j++) {
            if (!usedPosting[j]) {
                LedgerPosting posting = postings.get(j);
                unmatchedLedger.add(posting);
                breaks.add(new ReconciliationBreak(
                        ReconciliationBreakType.UNMATCHED_LEDGER,
                        posting.reference(),
                        posting.date(),
                        posting.amount(),
                        "ledger posting was not found on the statement"));
            }
        }

        if (!ledgerClosingBalance.equals(statementClosingBalance)) {
            Money difference = ledgerClosingBalance.subtract(statementClosingBalance);
            breaks.add(new ReconciliationBreak(
                    ReconciliationBreakType.BALANCE_MISMATCH,
                    null,
                    null,
                    difference,
                    "ledger closing balance " + ledgerClosingBalance
                            + " differs from statement closing balance "
                            + statementClosingBalance + " by " + difference));
        }

        return new ReconciliationResult(
                matchedCount,
                unmatchedStatement,
                unmatchedLedger,
                breaks,
                ledgerClosingBalance,
                statementClosingBalance);
    }
}
