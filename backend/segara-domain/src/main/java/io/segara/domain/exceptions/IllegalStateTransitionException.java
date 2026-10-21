package io.segara.domain.exceptions;

/**
 * Raised when a payment is asked to move to a state that is not reachable
 * from its current state, or when maker-checker rules are violated.
 */
public class IllegalStateTransitionException extends RuntimeException {

    public IllegalStateTransitionException(String message) {
        super(message);
    }
}
