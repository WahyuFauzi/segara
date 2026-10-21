package io.segara.core.usecase.auth;

import io.segara.core.port.MetricsPort;
import io.segara.core.port.PasswordHasher;
import io.segara.core.port.TokenService;
import io.segara.core.port.UserRepository;
import io.segara.domain.exceptions.InvalidCredentialsException;
import io.segara.domain.exceptions.UserInactiveException;
import io.segara.domain.identity.User;

import java.util.Objects;
import java.util.Optional;

/**
 * Verifies a username/password pair and issues an access token.
 *
 * <p>Unknown usernames still run a hash comparison so response timing does not
 * reveal whether an account exists.
 */
public class Authenticate {

    /**
     * A valid BCrypt hash used only to equalize work for unknown usernames.
     * It does not correspond to any seeded credential.
     */
    private static final String DUMMY_HASH =
            "$2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG";

    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final MetricsPort metrics;

    public Authenticate(
            UserRepository users,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            MetricsPort metrics) {
        this.users = Objects.requireNonNull(users, "user repository");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "password hasher");
        this.tokenService = Objects.requireNonNull(tokenService, "token service");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public LoginResult execute(LoginCommand command) {
        Objects.requireNonNull(command, "command");
        try {
            String username = User.normalizeUsername(command.username());
            String password = command.password();

            if (username == null || username.isBlank() || password == null || password.isBlank()) {
                throw new InvalidCredentialsException();
            }

            Optional<User> found = users.findByUsername(username);
            if (found.isEmpty()) {
                passwordHasher.matches(password, DUMMY_HASH);
                throw new InvalidCredentialsException();
            }

            User user = found.get();
            if (!passwordHasher.matches(password, user.passwordHash())) {
                throw new InvalidCredentialsException();
            }
            if (!user.active()) {
                throw new UserInactiveException(user.username());
            }

            LoginResult result = new LoginResult(
                    tokenService.issue(user),
                    "Bearer",
                    tokenService.expiresInSeconds(),
                    user);
            metrics.counter(
                    "segara.auth.logins", MetricsPort.Tag.of("outcome", "success"));
            return result;
        } catch (RuntimeException ex) {
            metrics.counter(
                    "segara.auth.logins", MetricsPort.Tag.of("outcome", "failure"));
            throw ex;
        }
    }
}
