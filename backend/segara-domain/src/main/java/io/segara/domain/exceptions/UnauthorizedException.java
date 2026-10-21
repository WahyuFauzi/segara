package io.segara.domain.exceptions;

/**
 * Raised when an unauthenticated or unparsable credential is presented.
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
