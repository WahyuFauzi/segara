package io.segara.app.paymentbatch;

import io.segara.core.port.ParsedPaymentBatch;
import io.segara.core.port.ParsedPaymentBatchLine;
import io.segara.domain.exceptions.PaymentBatchFormatException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvPaymentBatchParserTest {

    private final CsvPaymentBatchParser parser = new CsvPaymentBatchParser();

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void parsesValidRowsAndQuotedDescriptions() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        String csv = "\uFEFFdestinationAccountId,amount,description\n"
                + first + ",125.00,Supplier invoice\n"
                + "\n"
                + second + ",80.50,\"Hosting, October\"\n";

        ParsedPaymentBatch parsed = parser.parse(utf8(csv));

        assertEquals(2, parsed.lines().size());
        ParsedPaymentBatchLine one = parsed.lines().get(0);
        assertEquals(1, one.rowIndex());
        assertEquals(first, one.destinationAccountId());
        assertEquals(new BigDecimal("125.00"), one.amount());
        assertNull(one.error());

        ParsedPaymentBatchLine two = parsed.lines().get(1);
        assertEquals(2, two.rowIndex());
        assertEquals(second, two.destinationAccountId());
        assertEquals("Hosting, October", two.description());
    }

    @Test
    void reportsRowErrorsWithoutRejectingTheFile() {
        UUID valid = UUID.randomUUID();
        String csv = "destinationAccountId,amount,description\n"
                + "not-a-uuid,5.00,Bad destination\n"
                + valid + ",not-a-number,Bad amount\n"
                + valid + ",-2.00,Negative\n"
                + valid + ",10.00,Good\n";

        ParsedPaymentBatch parsed = parser.parse(utf8(csv));

        assertEquals(4, parsed.lines().size());
        assertTrue(parsed.lines().get(0).error().contains("invalid destinationAccountId"));
        assertTrue(parsed.lines().get(1).error().contains("invalid amount"));
        assertTrue(parsed.lines().get(2).error().contains("greater than zero"));
        assertTrue(parsed.lines().get(3).isValid());
        assertNotNull(parsed.lines().get(3).destinationAccountId());
    }

    @Test
    void rejectsMissingOrWrongHeaders() {
        assertThrows(PaymentBatchFormatException.class,
                () -> parser.parse(utf8("date,reference,amount\n2026-10-19,R,1.00\n")));
        assertThrows(PaymentBatchFormatException.class,
                () -> parser.parse(utf8("destinationAccountId,amount\n")));
    }

    @Test
    void rejectsEmptyFiles() {
        assertThrows(PaymentBatchFormatException.class, () -> parser.parse(new byte[0]));
        assertThrows(PaymentBatchFormatException.class,
                () -> parser.parse(utf8("destinationAccountId,amount,description\n")));
    }
}
