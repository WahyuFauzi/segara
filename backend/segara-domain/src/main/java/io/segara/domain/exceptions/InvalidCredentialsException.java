package io.segara.domain.exceptions;

/**
 * Raised when a login attempt cannot be authenticated. The message is
 * intentionally generic so callers do not learn whether the username exists.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("invalid username or password");
    }
}
