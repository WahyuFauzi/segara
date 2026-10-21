package io.segara.domain.reconciliation.statement;

import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatementLineTest {

    private static final LocalDate DATE = LocalDate.parse("2026-10-19");

    @Test
    void keepsSignedAmounts() {
        StatementLine inflow = new StatementLine(
                DATE, "IN-1", Money.of("10.00", Asset.USD), "Inflow");
        StatementLine outflow = new StatementLine(
                DATE, "OUT-1", Money.of("-10.00", Asset.USD), "Outflow");

        assertTrue(inflow.amount().isPositive());
        assertTrue(outflow.amount().isNegative());
        assertEquals(Money.of("-10.00", Asset.USD), outflow.amount());
    }

    @Test
    void normalizesBlankReferencesToNull() {
        StatementLine blank = new StatementLine(
                DATE, "   ", Money.of("1.00", Asset.USD), "No ref");
        StatementLine missing = new StatementLine(
                DATE, null, Money.of("1.00", Asset.USD), "No ref");

        assertNull(blank.reference());
        assertNull(missing.reference());
        assertFalse(blank.hasReference());
        assertFalse(missing.hasReference());
    }

    @Test
    void trimsReferencesAndDescriptions() {
        StatementLine line = new StatementLine(
                DATE, "  PAY-1  ", Money.of("1.00", Asset.USD), "  Supplier payment  ");

        assertEquals("PAY-1", line.reference());
        assertEquals("Supplier payment", line.description());
        assertTrue(line.hasReference());
    }

    @Test
    void treatsMissingDescriptionAsAnEmptyString() {
        StatementLine line = new StatementLine(
                DATE, null, Money.of("1.00", Asset.USD), null);

        assertEquals("", line.description());
    }

    @Test
    void rejectsZeroAmountsAndMissingRequiredFields() {
        assertThrows(IllegalArgumentException.class, () -> new StatementLine(
                DATE, "ZERO", Money.zero(Asset.USD), "Zero"));
        assertThrows(NullPointerException.class, () -> new StatementLine(
                null, "X", Money.of("1.00", Asset.USD), "No date"));
        assertThrows(NullPointerException.class, () -> new StatementLine(
                DATE, "X", null, "No amount"));
    }
}
