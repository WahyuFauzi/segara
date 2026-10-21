package io.segara.domain.payments.batch;

import io.segara.domain.common.PaymentId;

import java.util.Objects;

/**
 * Outcome of processing one batch line. Exactly one of {@code paymentId} or
 * {@code error} is set once the line has been processed.
 */
public record PaymentBatchLineResult(
        PaymentBatchLineStatus status,
        PaymentId paymentId,
        String error) {

    public PaymentBatchLineResult {
        Objects.requireNonNull(status, "line result status");
        switch (status) {
            case PENDING -> {
                if (paymentId != null || error != null) {
                    throw new IllegalArgumentException(
                            "a pending line must not have a payment id or error");
                }
            }
            case SUCCEEDED -> {
                Objects.requireNonNull(paymentId, "succeeded line payment id");
                if (error != null) {
                    throw new IllegalArgumentException(
                            "a succeeded line must not have an error");
                }
            }
            case FAILED -> {
                if (paymentId != null) {
                    throw new IllegalArgumentException(
                            "a failed line must not have a payment id");
                }
                if (error == null || error.isBlank()) {
                    throw new IllegalArgumentException("a failed line needs an error reason");
                }
                error = error.trim();
            }
        }
    }

    public static PaymentBatchLineResult pending() {
        return new PaymentBatchLineResult(PaymentBatchLineStatus.PENDING, null, null);
    }

    public static PaymentBatchLineResult succeeded(PaymentId paymentId) {
        return new PaymentBatchLineResult(
                PaymentBatchLineStatus.SUCCEEDED, paymentId, null);
    }

    public static PaymentBatchLineResult failed(String reason) {
        return new PaymentBatchLineResult(PaymentBatchLineStatus.FAILED, null, reason);
    }

    public boolean isPending() {
        return status == PaymentBatchLineStatus.PENDING;
    }

    public boolean isSucceeded() {
        return status == PaymentBatchLineStatus.SUCCEEDED;
    }

    public boolean isFailed() {
        return status == PaymentBatchLineStatus.FAILED;
    }
}
