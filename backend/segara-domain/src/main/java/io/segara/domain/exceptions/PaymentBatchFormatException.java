package io.segara.domain.exceptions;

/**
 * Raised when a payment-batch file cannot be parsed at the file level (missing
 * header, empty file). Per-row problems are reported in the batch result
 * instead. The message is safe to surface to the API caller.
 */
public class PaymentBatchFormatException extends RuntimeException {

    public PaymentBatchFormatException(String message) {
        super(message);
    }

    public PaymentBatchFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
