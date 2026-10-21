package io.segara.domain.payments.batch;

import io.segara.domain.common.PaymentId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentBatchLineResultTest {

    @Test
    void pendingCarriesNeitherPaymentNorError() {
        PaymentBatchLineResult result = PaymentBatchLineResult.pending();

        assertEquals(PaymentBatchLineStatus.PENDING, result.status());
        assertNull(result.paymentId());
        assertNull(result.error());
        assertTrue(result.isPending());
    }

    @Test
    void succeededRequiresAPaymentId() {
        PaymentId paymentId = PaymentId.random();

        PaymentBatchLineResult result = PaymentBatchLineResult.succeeded(paymentId);

        assertEquals(PaymentBatchLineStatus.SUCCEEDED, result.status());
        assertEquals(paymentId, result.paymentId());
        assertNull(result.error());
        assertTrue(result.isSucceeded());
        assertThrows(NullPointerException.class,
                () -> new PaymentBatchLineResult(PaymentBatchLineStatus.SUCCEEDED, null, null));
    }

    @Test
    void failedRequiresANonBlankErrorAndTrimsIt() {
        PaymentBatchLineResult result = PaymentBatchLineResult.failed("  bad amount  ");

        assertEquals(PaymentBatchLineStatus.FAILED, result.status());
        assertNull(result.paymentId());
        assertEquals("bad amount", result.error());
        assertTrue(result.isFailed());

        assertThrows(IllegalArgumentException.class,
                () -> new PaymentBatchLineResult(PaymentBatchLineStatus.FAILED, null, "   "));
        assertThrows(IllegalArgumentException.class,
                () -> new PaymentBatchLineResult(PaymentBatchLineStatus.FAILED, null, null));
    }

    @Test
    void rejectsContradictoryCombinations() {
        PaymentId paymentId = PaymentId.random();

        assertThrows(IllegalArgumentException.class, () -> new PaymentBatchLineResult(
                PaymentBatchLineStatus.PENDING, paymentId, null));
        assertThrows(IllegalArgumentException.class, () -> new PaymentBatchLineResult(
                PaymentBatchLineStatus.PENDING, null, "error"));
        assertThrows(IllegalArgumentException.class, () -> new PaymentBatchLineResult(
                PaymentBatchLineStatus.SUCCEEDED, paymentId, "error"));
        assertThrows(IllegalArgumentException.class, () -> new PaymentBatchLineResult(
                PaymentBatchLineStatus.FAILED, paymentId, "error"));
    }
}
