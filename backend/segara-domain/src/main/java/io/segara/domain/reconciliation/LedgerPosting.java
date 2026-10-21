package io.segara.domain.reconciliation;

import io.segara.domain.money.Money;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A single signed posting on the internal ledger, enriched with the journal
 * entry metadata needed for statement matching. Positive is a debit; negative
 * is a credit.
 */
public record LedgerPosting(
        String entryId,
        String reference,
        LocalDate date,
        Money amount,
        String description) {

    public LedgerPosting {
        Objects.requireNonNull(entryId, "journal entry id");
        Objects.requireNonNull(date, "posting date");
        Objects.requireNonNull(amount, "posting amount");
        if (amount.isZero()) {
            throw new IllegalArgumentException("ledger posting amount must not be zero");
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
