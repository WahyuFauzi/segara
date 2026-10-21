package io.segara.app.statement;

import io.segara.core.port.ParsedStatement;
import io.segara.core.port.ParsedStatementLine;
import io.segara.core.port.StatementParser;
import io.segara.domain.exceptions.StatementFormatException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parses the canonical Segara statement CSV format:
 *
 * <pre>
 * date,reference,amount,description
 * 2026-10-01,OB-1,1000.00,Opening balance
 * 2026-10-02,PAY-1,-150.00,Supplier payment
 * </pre>
 *
 * Amounts are signed (positive = inflow/credit, negative = outflow/debit).
 * Fields may be quoted when they contain commas; a UTF-8 BOM is tolerated.
 */
@Component
public class CsvStatementParser implements StatementParser {

    private static final List<String> HEADER =
            List.of("date", "reference", "amount", "description");

    @Override
    public ParsedStatement parse(byte[] content) {
        if (content == null || content.length == 0) {
            throw new StatementFormatException("statement file is empty");
        }

        String text = new String(content, StandardCharsets.UTF_8);
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }

        List<CsvRow> rows = readRows(text);
        int headerIndex = firstNonBlank(rows, 0);
        if (headerIndex < 0) {
            throw new StatementFormatException("statement file is empty");
        }

        CsvRow header = rows.get(headerIndex);
        validateHeader(header);

        List<ParsedStatementLine> lines = new ArrayList<>();
        for (int i = headerIndex + 1; i < rows.size(); i++) {
            CsvRow row = rows.get(i);
            if (row.isBlank()) {
                continue;
            }
            lines.add(parseLine(row));
        }

        if (lines.isEmpty()) {
            throw new StatementFormatException(
                    "statement file must contain at least one transaction line");
        }

        LocalDate periodStart = lines.stream()
                .map(ParsedStatementLine::date)
                .min(LocalDate::compareTo)
                .orElseThrow();
        LocalDate periodEnd = lines.stream()
                .map(ParsedStatementLine::date)
                .max(LocalDate::compareTo)
                .orElseThrow();

        return new ParsedStatement(lines, periodStart, periodEnd);
    }

    private int firstNonBlank(List<CsvRow> rows, int from) {
        for (int i = from; i < rows.size(); i++) {
            if (!rows.get(i).isBlank()) {
                return i;
            }
        }
        return -1;
    }

    private void validateHeader(CsvRow row) {
        if (row.cells().size() != HEADER.size()) {
            throw new StatementFormatException(
                    "invalid CSV header on line " + row.lineNumber()
                            + ": expected date,reference,amount,description");
        }
        for (int i = 0; i < HEADER.size(); i++) {
            String actual = row.cells().get(i).trim().toLowerCase(Locale.ROOT);
            if (!HEADER.get(i).equals(actual)) {
                throw new StatementFormatException(
                        "invalid CSV header on line " + row.lineNumber()
                                + ": expected date,reference,amount,description");
            }
        }
    }

    private ParsedStatementLine parseLine(CsvRow row) {
        if (row.cells().size() != HEADER.size()) {
            throw new StatementFormatException(
                    "line " + row.lineNumber() + ": expected 4 columns "
                            + "(date,reference,amount,description) but found "
                            + row.cells().size());
        }

        String dateText = row.cells().get(0).trim();
        String reference = row.cells().get(1).trim();
        String amountText = row.cells().get(2).trim();
        String description = row.cells().get(3).trim();

        if (dateText.isEmpty()) {
            throw new StatementFormatException(
                    "line " + row.lineNumber() + ": date is required");
        }
        if (amountText.isEmpty()) {
            throw new StatementFormatException(
                    "line " + row.lineNumber() + ": amount is required");
        }

        LocalDate date;
        try {
            date = LocalDate.parse(dateText);
        } catch (DateTimeParseException ex) {
            throw new StatementFormatException(
                    "line " + row.lineNumber() + ": invalid date '" + dateText
                            + "' (expected yyyy-MM-dd)");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(amountText);
        } catch (NumberFormatException ex) {
            throw new StatementFormatException(
                    "line " + row.lineNumber() + ": invalid amount '" + amountText + "'");
        }
        if (amount.signum() == 0) {
            throw new StatementFormatException(
                    "line " + row.lineNumber() + ": amount must not be zero");
        }

        return new ParsedStatementLine(
                date,
                reference.isEmpty() ? null : reference,
                amount,
                description);
    }

    private List<CsvRow> readRows(String text) {
        List<CsvRow> rows = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder field = new StringBuilder();

        boolean inQuotes = false;
        boolean fieldWasQuoted = false;
        int line = 1;
        int rowLine = 1;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    if (c == '\n') {
                        line++;
                    }
                    field.append(c);
                }
                continue;
            }

            switch (c) {
                case '"' -> {
                    if (!field.isEmpty()) {
                        throw new StatementFormatException(
                                "line " + line + ": unexpected quote inside an unquoted field");
                    }
                    inQuotes = true;
                    fieldWasQuoted = true;
                }
                case ',' -> {
                    cells.add(field.toString());
                    field.setLength(0);
                    fieldWasQuoted = false;
                }
                case '\r' -> {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                        i++;
                    }
                    cells.add(field.toString());
                    rows.add(new CsvRow(rowLine, List.copyOf(cells)));
                    cells.clear();
                    field.setLength(0);
                    fieldWasQuoted = false;
                    line++;
                    rowLine = line;
                }
                case '\n' -> {
                    cells.add(field.toString());
                    rows.add(new CsvRow(rowLine, List.copyOf(cells)));
                    cells.clear();
                    field.setLength(0);
                    fieldWasQuoted = false;
                    line++;
                    rowLine = line;
                }
                default -> field.append(c);
            }
        }

        if (inQuotes) {
            throw new StatementFormatException(
                    "line " + rowLine + ": unterminated quoted field");
        }

        if (!field.isEmpty() || !cells.isEmpty() || fieldWasQuoted) {
            cells.add(field.toString());
            rows.add(new CsvRow(rowLine, List.copyOf(cells)));
        }

        return rows;
    }

    private record CsvRow(int lineNumber, List<String> cells) {

        boolean isBlank() {
            return cells.stream().allMatch(String::isBlank);
        }
    }
}
