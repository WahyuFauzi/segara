package io.segara.domain.payments.batch;

/**
 * Result state of one row in a payment batch.
 */
public enum PaymentBatchLineStatus {
    PENDING,
    SUCCEEDED,
    FAILED
}
