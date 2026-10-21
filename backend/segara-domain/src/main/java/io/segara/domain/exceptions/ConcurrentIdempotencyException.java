package io.segara.domain.exceptions;

/**
 * Raised when two concurrent requests race to persist the same idempotency
 * key. The caller should re-read the winner and replay it.
 */
public class ConcurrentIdempotencyException extends RuntimeException {

    public ConcurrentIdempotencyException(String message) {
        super(message);
    }
}
