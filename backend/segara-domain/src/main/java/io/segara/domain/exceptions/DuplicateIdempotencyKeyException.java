package io.segara.domain.exceptions;

/**
 * Raised when an idempotency key is replayed with a different request payload.
 */
public class DuplicateIdempotencyKeyException extends RuntimeException {

    public DuplicateIdempotencyKeyException(String message) {
        super(message);
    }
}
