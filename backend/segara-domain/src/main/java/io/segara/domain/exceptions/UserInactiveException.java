package io.segara.domain.exceptions;

/**
 * Raised when a known user is disabled and therefore may not authenticate.
 */
public class UserInactiveException extends RuntimeException {

    public UserInactiveException(String username) {
        super("user is inactive: " + username);
    }
}
