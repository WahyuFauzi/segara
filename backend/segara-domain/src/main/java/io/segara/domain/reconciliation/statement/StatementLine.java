package io.segara.domain.reconciliation.statement;

import io.segara.domain.money.Money;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One transaction line on an external bank statement.
 *
 * <p>Amounts are signed from the account holder's perspective: a positive
 * amount is an inflow/credit, a negative amount is an outflow/debit.
 */
public record StatementLine(
        LocalDate date,
        String reference,
        Money amount,
        String description) {

    public StatementLine {
        Objects.requireNonNull(date, "statement line date");
        Objects.requireNonNull(amount, "statement line amount");
        if (amount.isZero()) {
            throw new IllegalArgumentException("statement line amount must not be zero");
        }
        reference = normalize(reference);
        description = description == null ? "" : description.trim();
    }

    private static String normalize(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        return reference.trim();
    }

    public boolean hasReference() {
        return reference != null;
    }
}
