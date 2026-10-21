package io.segara.app.statement;

import io.segara.core.port.ParsedStatement;
import io.segara.core.port.ParsedStatementLine;
import io.segara.domain.exceptions.StatementFormatException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvStatementParserTest {

    private static final String HEADER = "date,reference,amount,description";

    private final CsvStatementParser parser = new CsvStatementParser();

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void parsesValidRowsAndDerivesThePeriod() {
        String csv = HEADER + "\n"
                + "2026-10-02,PAY-1,-150.00,Supplier payment\n"
                + "2026-10-01,OB-1,1000.00,Opening balance\n"
                + "\n"
                + "2026-10-03,IN-1,50.00,\"Interest, net\"\n";

        ParsedStatement statement = parser.parse(utf8(csv));

        assertEquals(3, statement.lines().size());
        assertEquals(LocalDate.parse("2026-10-01"), statement.periodStart());
        assertEquals(LocalDate.parse("2026-10-03"), statement.periodEnd());

        ParsedStatementLine first = statement.lines().get(0);
        assertEquals(LocalDate.parse("2026-10-02"), first.date());
        assertEquals("PAY-1", first.reference());
        assertEquals(new BigDecimal("-150.00"), first.amount());
        assertEquals("Supplier payment", first.description());

        assertEquals("Interest, net", statement.lines().get(2).description());
    }

    @Test
    void toleratesABomCrLfAndBlankLeadingLines() {
        String csv = "\uFEFF\n"
                + HEADER + "\r\n"
                + "2026-10-01,OB-1,1000.00,Opening balance\r\n";

        ParsedStatement statement = parser.parse(utf8(csv));

        assertEquals(1, statement.lines().size());
    }

    @Test
    void matchesTheHeaderCaseInsensitivelyAndTrimsIt() {
        String csv = " DATE , Reference ,AMOUNT, Description \n"
                + "2026-10-01,OB-1,1.00,Opening\n";

        assertEquals(1, parser.parse(utf8(csv)).lines().size());
    }

    @Test
    void normalizesMissingReferencesToNull() {
        String csv = HEADER + "\n"
                + "2026-10-01,,1.00,No reference\n";

        assertNull(parser.parse(utf8(csv)).lines().get(0).reference());
    }

    @Test
    void rejectsEmptyFilesAndHeaderOnlyFiles() {
        assertThrows(StatementFormatException.class, () -> parser.parse(null));
        assertThrows(StatementFormatException.class, () -> parser.parse(new byte[0]));
        assertThrows(StatementFormatException.class, () -> parser.parse(utf8("   \n\n")));
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n")));
    }

    @Test
    void rejectsWrongHeaders() {
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8("date,reference,amount\n2026-10-01,R,1.00\n")));
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8("date,amount,description\n2026-10-01,1.00,X\n")));
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8("timestamp,reference,amount,description\n")));
    }

    @Test
    void rejectsRowsWithTheWrongColumnCount() {
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n2026-10-01,OB-1,1.00\n")));
    }

    @Test
    void rejectsMissingDateAndAmount() {
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n,OB-1,1.00,X\n")));
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n2026-10-01,OB-1,,X\n")));
    }

    @Test
    void rejectsInvalidDates() {
        StatementFormatException error = assertThrows(
                StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n01/10/2026,OB-1,1.00,X\n")));

        assertTrue(error.getMessage().contains("invalid date"));
    }

    @Test
    void rejectsInvalidAndZeroAmounts() {
        StatementFormatException badNumber = assertThrows(
                StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n2026-10-01,OB-1,not-a-number,X\n")));
        assertTrue(badNumber.getMessage().contains("invalid amount"));

        StatementFormatException zero = assertThrows(
                StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n2026-10-01,OB-1,0.00,X\n")));
        assertTrue(zero.getMessage().contains("must not be zero"));
    }

    @Test
    void rejectsUnterminatedQuotes() {
        StatementFormatException error = assertThrows(
                StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n2026-10-01,OB-1,1.00,\"unterminated\n")));

        assertTrue(error.getMessage().contains("unterminated quoted field"));
    }

    @Test
    void rejectsAQuoteInsideAnUnquotedField() {
        assertThrows(StatementFormatException.class,
                () -> parser.parse(utf8(HEADER + "\n2026-10-01,OB\"1,1.00,X\n")));
    }

    @Test
    void supportsEscapedQuotesAndEmbeddedNewlinesInQuotedFields() {
        String csv = HEADER + "\n"
                + "2026-10-01,OB-1,1.00,\"Line one\nLine \"\"two\"\"\"\n";

        ParsedStatementLine line = parser.parse(utf8(csv)).lines().get(0);

        assertEquals("Line one\nLine \"two\"", line.description());
    }
}
