package io.segara.core.usecase.auth;

import io.segara.core.port.Clock;
import io.segara.core.port.PasswordHasher;
import io.segara.core.port.TransactionRunner;
import io.segara.core.port.UserRepository;
import io.segara.domain.identity.User;

import java.util.Objects;

/**
 * Creates a user within the caller's tenant. Only ADMIN callers reach this use
 * case (enforced at the web boundary); the password is hashed before it touches
 * persistence.
 */
public class CreateUser {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final Clock clock;
    private final TransactionRunner transactions;

    public CreateUser(
            UserRepository users,
            PasswordHasher passwordHasher,
            Clock clock,
            TransactionRunner transactions) {
        this.users = Objects.requireNonNull(users, "user repository");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "password hasher");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
    }

    public User execute(CreateUserCommand command) {
        Objects.requireNonNull(command, "command");
        String username = User.normalizeUsername(command.username());
        requirePassword(command.password());

        return transactions.execute(() -> {
            if (users.existsByUsername(username)) {
                throw new IllegalArgumentException("username already exists: " + username);
            }
            User user = User.create(
                    command.tenantId(),
                    username,
                    passwordHasher.hash(command.password()),
                    command.role(),
                    clock.now());
            return users.save(user);
        });
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }
}
