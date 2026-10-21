package io.segara.domain.exceptions;

/**
 * Signals that a payment would overdraw its source account.
 *
 * <p><strong>Deferred:</strong> account holds and available-balance tracking are
 * not implemented yet. No use case throws this exception today, and payments
 * are not rejected for insufficient funds; the ledger simply allows a negative
 * balance. The API mapping in
 * {@code io.segara.app.web.error.GlobalExceptionHandler} and the import-time
 * reference in the payment-batch flow exist so the seam is ready when holds and
 * balance checks are introduced. Do not treat its presence as evidence that
 * funding is enforced.
 */
public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(String message) {
        super(message);
    }
}
