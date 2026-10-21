package io.segara.domain.exceptions;

/**
 * Raised when a journal entry does not balance per asset.
 */
public class UnbalancedEntryException extends RuntimeException {

    public UnbalancedEntryException(String message) {
        super(message);
    }
}
