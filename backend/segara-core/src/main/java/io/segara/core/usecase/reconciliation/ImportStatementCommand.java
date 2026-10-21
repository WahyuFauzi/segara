package io.segara.core.usecase.reconciliation;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Command to import one CSV statement for an account. The opening balance
 * defaults to zero when omitted. Period dates are optional; when absent they
 * are derived from the statement lines.
 */
public record ImportStatementCommand(
        TenantId tenantId,
        AccountId accountId,
        BigDecimal openingBalance,
        LocalDate periodStart,
        LocalDate periodEnd,
        String sourceFilename,
        byte[] content) {

    public ImportStatementCommand {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(accountId, "account id");
        Objects.requireNonNull(content, "statement content");
        if (content.length == 0) {
            throw new IllegalArgumentException("statement content must not be empty");
        }
        if ((periodStart == null) != (periodEnd == null)) {
            throw new IllegalArgumentException(
                    "period start and period end must be supplied together");
        }
        openingBalance = openingBalance == null ? BigDecimal.ZERO : openingBalance;
    }
}
