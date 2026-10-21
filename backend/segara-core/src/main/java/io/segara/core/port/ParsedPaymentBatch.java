package io.segara.core.port;

import java.util.List;
import java.util.Objects;

/**
 * Result of parsing a payment-batch CSV file. Each row carries either a valid
 * payment instruction or a parse error.
 */
public record ParsedPaymentBatch(List<ParsedPaymentBatchLine> lines) {

    public ParsedPaymentBatch {
        lines = List.copyOf(Objects.requireNonNull(lines, "parsed payment batch lines"));
        if (lines.isEmpty()) {
            throw new IllegalArgumentException(
                    "a payment batch file must contain at least one row");
        }
    }
}
