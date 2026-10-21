package io.segara.core.port;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * One row produced by a payment-batch parser. Rows that cannot be parsed are
 * still returned with an {@code error} so the importer can persist a per-row
 * failure instead of rejecting the entire file.
 */
public record ParsedPaymentBatchLine(
        int rowIndex,
        UUID destinationAccountId,
        BigDecimal amount,
        String description,
        String error) {

    public ParsedPaymentBatchLine {
        if (rowIndex < 1) {
            throw new IllegalArgumentException("parsed payment batch row index must be >= 1");
        }
        description = description == null ? null : description.trim();
        if (error == null || error.isBlank()) {
            error = null;
            Objects.requireNonNull(destinationAccountId, "parsed destination account id");
            Objects.requireNonNull(amount, "parsed payment batch amount");
            if (amount.signum() <= 0) {
                throw new IllegalArgumentException(
                        "parsed payment batch amount must be positive");
            }
        } else {
            error = error.trim();
        }
    }

    public static ParsedPaymentBatchLine valid(
            int rowIndex, UUID destinationAccountId, BigDecimal amount, String description) {
        return new ParsedPaymentBatchLine(
                rowIndex, destinationAccountId, amount, description, null);
    }

    public static ParsedPaymentBatchLine invalid(
            int rowIndex,
            UUID destinationAccountId,
            BigDecimal amount,
            String description,
            String error) {
        return new ParsedPaymentBatchLine(
                rowIndex, destinationAccountId, amount, description, error);
    }

    public boolean isValid() {
        return error == null;
    }
}
