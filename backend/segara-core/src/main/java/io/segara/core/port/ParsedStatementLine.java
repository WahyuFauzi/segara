package io.segara.core.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Asset-agnostic statement line produced by a statement parser. The import use
 * case applies the account's asset scale when turning it into a domain line.
 */
public record ParsedStatementLine(
        LocalDate date,
        String reference,
        BigDecimal amount,
        String description) {

    public ParsedStatementLine {
        Objects.requireNonNull(date, "parsed line date");
        Objects.requireNonNull(amount, "parsed line amount");
        if (reference != null && reference.isBlank()) {
            reference = null;
        }
        description = description == null ? "" : description.trim();
    }
}
