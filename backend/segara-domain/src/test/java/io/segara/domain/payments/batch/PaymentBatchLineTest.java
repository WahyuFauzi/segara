package io.segara.domain.payments.batch;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.PaymentId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentBatchLineTest {

    private static final PaymentBatchId BATCH = PaymentBatchId.random();
    private static final AccountId DESTINATION = AccountId.random();

    @Test
    void createsAPendingLineWithNormalizedDescription() {
        PaymentBatchLine line = PaymentBatchLine.pending(
                BATCH, 1, DESTINATION, new BigDecimal("10.00"), "  Supplier  ");

        assertEquals(1, line.rowIndex());
        assertEquals(DESTINATION, line.destinationAccountId());
        assertEquals(new BigDecimal("10.00"), line.amount());
        assertEquals("Supplier", line.description());
        assertTrue(line.result().isPending());
    }

    @Test
    void allowsFailedLinesWithoutDestinationOrAmount() {
        PaymentBatchLine line = PaymentBatchLine.failed(
                BATCH, 2, null, null, null, "  invalid amount  ");

        assertNull(line.destinationAccountId());
        assertNull(line.amount());
        assertNull(line.description());
        assertTrue(line.result().isFailed());
        assertEquals("invalid amount", line.result().error());
    }

    @Test
    void truncatesVeryLongFailureReasons() {
        String reason = "x".repeat(1500);

        PaymentBatchLine line = PaymentBatchLine.failed(
                BATCH, 1, null, null, null, reason);

        assertEquals(1000, line.result().error().length());
    }

    @Test
    void rejectsInvalidPendingLineData() {
        assertThrows(IllegalArgumentException.class, () -> PaymentBatchLine.pending(
                BATCH, 0, DESTINATION, new BigDecimal("10.00"), "row"));
        assertThrows(IllegalArgumentException.class, () -> PaymentBatchLine.pending(
                BATCH, 1, null, new BigDecimal("10.00"), "row"));
        assertThrows(IllegalArgumentException.class, () -> PaymentBatchLine.pending(
                BATCH, 1, DESTINATION, null, "row"));
        assertThrows(IllegalArgumentException.class, () -> PaymentBatchLine.pending(
                BATCH, 1, DESTINATION, BigDecimal.ZERO, "row"));
        assertThrows(IllegalArgumentException.class, () -> PaymentBatchLine.pending(
                BATCH, 1, DESTINATION, new BigDecimal("-1.00"), "row"));
    }

    @Test
    void withResultKeepsLineIdentity() {
        PaymentBatchLine line = PaymentBatchLine.pending(
                BATCH, 1, DESTINATION, new BigDecimal("10.00"), "row");

        PaymentBatchLine succeeded = line.withResult(PaymentBatchLineResult.succeeded(PaymentId.random()));

        assertEquals(line.id(), succeeded.id());
        assertEquals(line.batchId(), succeeded.batchId());
        assertEquals(line.rowIndex(), succeeded.rowIndex());
        assertEquals(line.amount(), succeeded.amount());
        assertTrue(succeeded.result().isSucceeded());
        assertThrows(NullPointerException.class, () -> line.withResult(null));
    }

    @Test
    void restoreKeepsEveryField() {
        PaymentBatchLineResult result = PaymentBatchLineResult.succeeded(PaymentId.random());

        PaymentBatchLine restored = PaymentBatchLine.restore(
                io.segara.domain.common.PaymentBatchLineId.random(),
                BATCH, 3, DESTINATION, new BigDecimal("4.50"), "Restored", result);

        assertEquals(3, restored.rowIndex());
        assertEquals(new BigDecimal("4.50"), restored.amount());
        assertEquals("Restored", restored.description());
        assertEquals(result, restored.result());
    }
}
