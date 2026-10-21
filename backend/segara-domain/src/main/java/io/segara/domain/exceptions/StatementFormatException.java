package io.segara.domain.exceptions;

/**
 * Raised when an imported bank statement cannot be parsed. The message is
 * intended to be safe to surface to the API caller.
 */
public class StatementFormatException extends RuntimeException {

    public StatementFormatException(String message) {
        super(message);
    }

    public StatementFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
