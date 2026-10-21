package io.segara.domain.payments.batch;

/**
 * Lifecycle of a CSV payment batch.
 *
 * <pre>
 * PARSED --process--> PROCESSED        (every line created a payment)
 *                   --process--> PARTIAL_FAILURE (some lines succeeded)
 *                   --process--> FAILED (no line created a payment)
 * </pre>
 */
public enum PaymentBatchStatus {
    PARSED,
    PROCESSED,
    PARTIAL_FAILURE,
    FAILED
}
