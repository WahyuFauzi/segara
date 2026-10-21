package io.segara.core.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Result of parsing an external statement file. Period metadata is derived from
 * the transaction dates; callers may override it at import time.
 */
public record ParsedStatement(
        List<ParsedStatementLine> lines,
        LocalDate periodStart,
        LocalDate periodEnd) {

    public ParsedStatement {
        lines = List.copyOf(Objects.requireNonNull(lines, "parsed statement lines"));
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("a statement file must contain at least one line");
        }
        Objects.requireNonNull(periodStart, "parsed period start");
        Objects.requireNonNull(periodEnd, "parsed period end");
        if (periodStart.isAfter(periodEnd)) {
            throw new IllegalArgumentException("parsed period start must not be after period end");
        }
    }
}
