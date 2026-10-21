package io.segara.app.web.dto;

import io.segara.domain.reconciliation.statement.BankStatement;
import io.segara.domain.reconciliation.statement.StatementLine;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record StatementResponse(
        String id,
        String tenantId,
        String accountId,
        String assetCode,
        int assetScale,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal openingBalance,
        BigDecimal closingBalance,
        String status,
        String sourceFilename,
        Instant importedAt,
        List<StatementLineResponse> lines) {

    public static StatementResponse from(BankStatement statement) {
        return new StatementResponse(
                statement.id().toString(),
                statement.tenantId().toString(),
                statement.accountId().toString(),
                statement.asset().code(),
                statement.asset().scale(),
                statement.periodStart(),
                statement.periodEnd(),
                statement.openingBalance().amount(),
                statement.closingBalance().amount(),
                statement.status().name(),
                statement.sourceFilename(),
                statement.importedAt(),
                statement.lines().stream().map(StatementLineResponse::from).toList());
    }

    public record StatementLineResponse(
            LocalDate date,
            String reference,
            BigDecimal amount,
            String description) {

        public static StatementLineResponse from(StatementLine line) {
            return new StatementLineResponse(
                    line.date(),
                    line.reference(),
                    line.amount().amount(),
                    line.description());
        }
    }
}
