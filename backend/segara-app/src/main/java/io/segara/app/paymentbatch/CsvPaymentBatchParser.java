package io.segara.app.paymentbatch;

import io.segara.core.port.ParsedPaymentBatch;
import io.segara.core.port.ParsedPaymentBatchLine;
import io.segara.core.port.PaymentBatchParser;
import io.segara.domain.exceptions.PaymentBatchFormatException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Parses the canonical Segara payment-batch CSV format:
 *
 * <pre>
 * destinationAccountId,amount,description
 * 11111111-1111-1111-1111-111111111111,125.00,Supplier invoice 42
 * 22222222-2222-2222-2222-222222222222,80.50,October hosting
 * </pre>
 *
 * <p>The source (funding) account is supplied separately to the import
 * endpoint, so every row must have the same payer. Amounts are positive.
 * Fields may be quoted when they contain commas; a UTF-8 BOM is tolerated.
 *
 * <p>File-level problems (missing header, empty file) throw
 * {@link PaymentBatchFormatException}. Row-level problems are returned as
 * failed {@link ParsedPaymentBatchLine}s so the import can report them per row.
 */
@Component
public class CsvPaymentBatchParser implements PaymentBatchParser {

    private static final List<String> HEADER =
            List.of("destinationaccountid", "amount", "description");
    private static final int MAX_DESCRIPTION_LENGTH = 1024;

    @Override
    public ParsedPaymentBatch parse(byte[] content) {
        if (content == null || content.length == 0) {
            throw new PaymentBatchFormatException("payment batch file is empty");
        }

        String text = new String(content, StandardCharsets.UTF_8);
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }

        List<CsvRow> rows = readRows(text);
        int headerIndex = firstNonBlank(rows, 0);
        if (headerIndex < 0) {
            throw new PaymentBatchFormatException("payment batch file is empty");
        }
        validateHeader(rows.get(headerIndex));

        List<ParsedPaymentBatchLine> lines = new ArrayList<>();
        int rowIndex = 0;
        for (int i = headerIndex + 1; i < rows.size(); i++) {
            CsvRow row = rows.get(i);
            if (row.isBlank()) {
                continue;
            }
            rowIndex++;
            lines.add(parseLine(row, rowIndex));
        }

        if (lines.isEmpty()) {
            throw new PaymentBatchFormatException(
                    "payment batch file must contain at least one payment row");
        }
        return new ParsedPaymentBatch(lines);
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
            throw invalidHeader(row);
        }
        for (int i = 0; i < HEADER.size(); i++) {
            String actual = row.cells().get(i).trim().toLowerCase(Locale.ROOT);
            if (!HEADER.get(i).equals(actual)) {
                throw invalidHeader(row);
            }
        }
    }

    private PaymentBatchFormatException invalidHeader(CsvRow row) {
        return new PaymentBatchFormatException(
                "invalid CSV header on line " + row.lineNumber()
                        + ": expected destinationAccountId,amount,description");
    }

    private ParsedPaymentBatchLine parseLine(CsvRow row, int rowIndex) {
        if (row.cells().size() != HEADER.size()) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex,
                    null,
                    null,
                    null,
                    "line " + row.lineNumber() + ": expected 3 columns "
                            + "(destinationAccountId,amount,description) but found "
                            + row.cells().size());
        }

        String destinationText = row.cells().get(0).trim();
        String amountText = row.cells().get(1).trim();
        String description = row.cells().get(2).trim();

        if (destinationText.isEmpty()) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex, null, null, description,
                    "line " + row.lineNumber() + ": destinationAccountId is required");
        }

        UUID destination;
        try {
            destination = UUID.fromString(destinationText);
        } catch (IllegalArgumentException ex) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex, null, null, description,
                    "line " + row.lineNumber() + ": invalid destinationAccountId '"
                            + destinationText + "' (expected a UUID)");
        }

        if (amountText.isEmpty()) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex, destination, null, description,
                    "line " + row.lineNumber() + ": amount is required");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(amountText);
        } catch (NumberFormatException ex) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex, destination, null, description,
                    "line " + row.lineNumber() + ": invalid amount '" + amountText + "'");
        }

        if (amount.signum() <= 0) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex, destination, amount, description,
                    "line " + row.lineNumber() + ": amount must be greater than zero");
        }

        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            return ParsedPaymentBatchLine.invalid(
                    rowIndex, destination, amount, description,
                    "line " + row.lineNumber() + ": description is longer than "
                            + MAX_DESCRIPTION_LENGTH + " characters");
        }

        return ParsedPaymentBatchLine.valid(
                rowIndex, destination, amount, description);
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
                        throw new PaymentBatchFormatException(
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
            throw new PaymentBatchFormatException(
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
