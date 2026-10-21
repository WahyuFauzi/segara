package io.segara.domain.reconciliation;

import io.segara.domain.money.Money;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A mismatch produced by a reconciliation run. Reference, date and amount are
 * optional because a balance-level break is not tied to one transaction.
 */
public record ReconciliationBreak(
        ReconciliationBreakType type,
        String reference,
        LocalDate date,
        Money amount,
        String details) {

    public ReconciliationBreak {
        Objects.requireNonNull(type, "break type");
        Objects.requireNonNull(details, "break details");
        if (details.isBlank()) {
            throw new IllegalArgumentException("break details must not be blank");
        }
        if (reference != null && reference.isBlank()) {
            reference = null;
        }
        details = details.trim();
    }
}
