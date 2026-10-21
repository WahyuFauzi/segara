package io.segara.app.web.dto;

import io.segara.domain.reconciliation.LedgerPosting;
import io.segara.domain.reconciliation.ReconciliationBreak;
import io.segara.domain.reconciliation.ReconciliationResult;
import io.segara.domain.reconciliation.ReconciliationRun;
import io.segara.domain.reconciliation.statement.StatementLine;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ReconciliationResponse(
        String id,
        String tenantId,
        String accountId,
        String statementId,
        String assetCode,
        int assetScale,
        LocalDate periodStart,
        LocalDate periodEnd,
        String status,
        int matchedCount,
        int unmatchedStatementCount,
        int unmatchedLedgerCount,
        int breakCount,
        boolean balanced,
        BigDecimal ledgerClosingBalance,
        BigDecimal statementClosingBalance,
        Instant createdAt,
        List<UnmatchedStatementLine> unmatchedStatement,
        List<UnmatchedLedgerPosting> unmatchedLedger,
        List<Break> breaks) {

    public static ReconciliationResponse from(ReconciliationRun run) {
        ReconciliationResult result = run.result();
        return new ReconciliationResponse(
                run.id().toString(),
                run.tenantId().toString(),
                run.accountId().toString(),
                run.statementId().toString(),
                run.asset().code(),
                run.asset().scale(),
                run.periodStart(),
                run.periodEnd(),
                run.status().name(),
                result.matchedCount(),
                result.unmatchedStatementCount(),
                result.unmatchedLedgerCount(),
                result.breakCount(),
                result.balanced(),
                result.ledgerClosingBalance().amount(),
                result.statementClosingBalance().amount(),
                run.createdAt(),
                result.unmatchedStatementLines().stream()
                        .map(UnmatchedStatementLine::from)
                        .toList(),
                result.unmatchedLedgerPostings().stream()
                        .map(UnmatchedLedgerPosting::from)
                        .toList(),
                result.breaks().stream().map(Break::from).toList());
    }

    public record UnmatchedStatementLine(
            LocalDate date,
            String reference,
            BigDecimal amount,
            String description) {

        public static UnmatchedStatementLine from(StatementLine line) {
            return new UnmatchedStatementLine(
                    line.date(),
                    line.reference(),
                    line.amount().amount(),
                    line.description());
        }
    }

    public record UnmatchedLedgerPosting(
            String entryId,
            LocalDate date,
            String reference,
            BigDecimal amount,
            String description) {

        public static UnmatchedLedgerPosting from(LedgerPosting posting) {
            return new UnmatchedLedgerPosting(
                    posting.entryId(),
                    posting.date(),
                    posting.reference(),
                    posting.amount().amount(),
                    posting.description());
        }
    }

    public record Break(
            String type,
            String reference,
            LocalDate date,
            BigDecimal amount,
            String details) {

        public static Break from(ReconciliationBreak reconciliationBreak) {
            return new Break(
                    reconciliationBreak.type().name(),
                    reconciliationBreak.reference(),
                    reconciliationBreak.date(),
                    reconciliationBreak.amount() == null
                            ? null
                            : reconciliationBreak.amount().amount(),
                    reconciliationBreak.details());
        }
    }
}
