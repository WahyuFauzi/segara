package io.segara.domain.payments.batch;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentBatchTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final AccountId SOURCE = AccountId.random();
    private static final UserId MAKER = UserId.random();
    private static final Instant NOW = Instant.parse("2026-10-19T09:00:00Z");

    private static PaymentBatch batch(PaymentBatchId id, List<PaymentBatchLine> lines) {
        return PaymentBatch.created(
                id, TENANT, "payments.csv", SOURCE, MAKER, lines, NOW);
    }

    private static PaymentBatchLine pending(PaymentBatchId id, int row, String amount) {
        return PaymentBatchLine.pending(
                id, row, AccountId.random(), new BigDecimal(amount), "Row " + row);
    }

    @Test
    void createsParsedBatchWithUniqueRows() {
        PaymentBatchId id = PaymentBatchId.random();
        PaymentBatch batch = batch(id, List.of(pending(id, 1, "10.00"), pending(id, 2, "20.00")));

        assertEquals(PaymentBatchStatus.PARSED, batch.status());
        assertEquals(2, batch.lineCount());
        assertEquals(0, batch.successCount());
        assertEquals(0, batch.failureCount());
        assertEquals("payments.csv", batch.fileName());
        assertEquals(SOURCE, batch.sourceAccountId());
        assertEquals(MAKER, batch.uploadedBy());
        assertTrue(batch.lines().stream().allMatch(line -> line.result().isPending()));
    }

    @Test
    void derivesProcessedWhenEveryLineSucceeds() {
        PaymentBatchId id = PaymentBatchId.random();
        PaymentBatch batch = batch(id, List.of(pending(id, 1, "10.00"), pending(id, 2, "20.00")));

        batch.recordResult(1, PaymentBatchLineResult.succeeded(PaymentId.random()), NOW);
        batch.recordResult(2, PaymentBatchLineResult.succeeded(PaymentId.random()), NOW);
        batch.complete(NOW);

        assertEquals(PaymentBatchStatus.PROCESSED, batch.status());
        assertEquals(2, batch.successCount());
        assertEquals(0, batch.failureCount());
    }

    @Test
    void derivesPartialFailureWhenSomeLinesFail() {
        PaymentBatchId id = PaymentBatchId.random();
        PaymentBatch batch = batch(id, List.of(pending(id, 1, "10.00"), pending(id, 2, "20.00")));

        batch.recordResult(1, PaymentBatchLineResult.succeeded(PaymentId.random()), NOW);
        batch.recordResult(2, PaymentBatchLineResult.failed("unknown destination"), NOW);
        batch.complete(NOW);

        assertEquals(PaymentBatchStatus.PARTIAL_FAILURE, batch.status());
        assertEquals(1, batch.successCount());
        assertEquals(1, batch.failureCount());
    }

    @Test
    void derivesFailedWhenNoLineSucceeds() {
        PaymentBatchId id = PaymentBatchId.random();
        PaymentBatch batch = batch(id, List.of(pending(id, 1, "10.00")));

        batch.recordResult(1, PaymentBatchLineResult.failed("bad amount"), NOW);
        batch.complete(NOW);

        assertEquals(PaymentBatchStatus.FAILED, batch.status());
        assertEquals(1, batch.failureCount());
    }

    @Test
    void keepsParseFailuresAsAuditLines() {
        PaymentBatchId id = PaymentBatchId.random();
        PaymentBatchLine failed = PaymentBatchLine.failed(
                id, 1, null, null, "broken", "line 2: amount is required");
        PaymentBatch batch = batch(id, List.of(failed));

        assertEquals(PaymentBatchStatus.PARSED, batch.status());
        assertTrue(batch.lines().get(0).result().isFailed());
        assertEquals("line 2: amount is required",
                batch.lines().get(0).result().error());
    }

    @Test
    void rejectsDuplicateRowIndexesAndForeignLines() {
        PaymentBatchId id = PaymentBatchId.random();
        assertThrows(IllegalArgumentException.class,
                () -> batch(id, List.of(pending(id, 1, "10.00"), pending(id, 1, "20.00"))));

        PaymentBatchId other = PaymentBatchId.random();
        assertThrows(IllegalArgumentException.class,
                () -> batch(id, List.of(pending(other, 1, "10.00"))));
    }

    @Test
    void rejectsInvalidPendingLineData() {
        PaymentBatchId id = PaymentBatchId.random();
        assertThrows(IllegalArgumentException.class,
                () -> PaymentBatchLine.pending(
                        id, 0, AccountId.random(), new BigDecimal("10.00"), "bad row"));
        assertThrows(IllegalArgumentException.class,
                () -> PaymentBatchLine.pending(
                        id, 1, null, new BigDecimal("10.00"), "missing destination"));
        assertThrows(IllegalArgumentException.class,
                () -> PaymentBatchLine.pending(
                        id, 1, AccountId.random(), new BigDecimal("0.00"), "zero"));
        assertThrows(IllegalArgumentException.class,
                () -> PaymentBatchLine.pending(
                        id, 1, AccountId.random(), new BigDecimal("-1.00"), "negative"));
    }

    @Test
    void rejectsEmptyBatchAndBlankFileName() {
        PaymentBatchId id = PaymentBatchId.random();
        assertThrows(IllegalArgumentException.class, () -> batch(id, List.of()));
        assertThrows(IllegalArgumentException.class, () -> PaymentBatch.created(
                id, TENANT, " ", SOURCE, MAKER, List.of(pending(id, 1, "1.00")), NOW));
    }

    @Test
    void refusesToCompleteWhileLinesArePendingOrToRecordTwice() {
        PaymentBatchId id = PaymentBatchId.random();
        PaymentBatch batch = batch(id, List.of(pending(id, 1, "10.00"), pending(id, 2, "20.00")));

        batch.recordResult(1, PaymentBatchLineResult.succeeded(PaymentId.random()), NOW);
        assertThrows(IllegalStateException.class, () -> batch.complete(NOW));
        assertThrows(IllegalStateException.class, () -> batch.recordResult(
                1, PaymentBatchLineResult.failed("again"), NOW));
    }
}
