package io.segara.core.usecase;

import io.segara.core.support.DirectTransactionRunner;
import io.segara.core.support.FakePasswordHasher;
import io.segara.core.support.FakeTokenService;
import io.segara.core.support.FixedClock;
import io.segara.core.support.InMemoryUserRepository;
import io.segara.core.port.MetricsPort;
import io.segara.core.usecase.auth.Authenticate;
import io.segara.core.usecase.auth.CreateUser;
import io.segara.core.usecase.auth.CreateUserCommand;
import io.segara.core.usecase.auth.LoginCommand;
import io.segara.core.usecase.auth.LoginResult;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.InvalidCredentialsException;
import io.segara.domain.exceptions.UserInactiveException;
import io.segara.domain.identity.Role;
import io.segara.domain.identity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthUseCaseTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-10-19T00:00:00Z");

    private InMemoryUserRepository users;
    private CreateUser createUser;
    private Authenticate authenticate;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        createUser = new CreateUser(
                users,
                new FakePasswordHasher(),
                new FixedClock(NOW),
                new DirectTransactionRunner());
        authenticate = new Authenticate(
                users,
                new FakePasswordHasher(),
                new FakeTokenService(),
                MetricsPort.NOOP);
    }

    @Test
    void createsAUserWithAHashedPassword() {
        User user = createUser.execute(new CreateUserCommand(
                TENANT, "  Maker.One  ", "maker123", Role.MAKER));

        assertEquals("maker.one", user.username());
        assertEquals(Role.MAKER, user.role());
        assertNotEquals("maker123", user.passwordHash());
        assertEquals(FakePasswordHasher.PREFIX + "maker123", user.passwordHash());
        assertTrue(users.findByUsername("maker.one").isPresent());
    }

    @Test
    void authenticatesAndIssuesAToken() {
        createUser.execute(new CreateUserCommand(TENANT, "maker", "maker123", Role.MAKER));

        LoginResult result = authenticate.execute(new LoginCommand("MAKER", "maker123"));

        assertEquals("token-for-maker", result.token());
        assertEquals("Bearer", result.tokenType());
        assertEquals(FakeTokenService.TTL_SECONDS, result.expiresInSeconds());
        assertEquals(Role.MAKER, result.user().role());
    }

    @Test
    void rejectsAWrongPasswordWithGenericInvalidCredentials() {
        createUser.execute(new CreateUserCommand(TENANT, "maker", "maker123", Role.MAKER));

        InvalidCredentialsException error = assertThrows(
                InvalidCredentialsException.class,
                () -> authenticate.execute(new LoginCommand("maker", "wrong-password")));
        assertEquals("invalid username or password", error.getMessage());
    }

    @Test
    void rejectsAnUnknownUsernameWithTheSameError() {
        assertThrows(InvalidCredentialsException.class,
                () -> authenticate.execute(new LoginCommand("nobody", "whatever123")));
    }

    @Test
    void rejectsInactiveUsersAfterVerifyingTheirPassword() {
        User user = User.restore(
                io.segara.domain.common.UserId.random(),
                TENANT,
                "disabled",
                FakePasswordHasher.PREFIX + "disabled123",
                Role.MAKER,
                false,
                NOW,
                NOW);
        users.save(user);

        assertThrows(UserInactiveException.class,
                () -> authenticate.execute(new LoginCommand("disabled", "disabled123")));
        assertThrows(InvalidCredentialsException.class,
                () -> authenticate.execute(new LoginCommand("disabled", "wrong-password")));
    }

    @Test
    void enforcesAPasswordLengthFloorAndUniqueUsernames() {
        assertThrows(IllegalArgumentException.class,
                () -> createUser.execute(new CreateUserCommand(
                        TENANT, "shortpwd", "short", Role.MAKER)));

        createUser.execute(new CreateUserCommand(TENANT, "maker", "maker123", Role.MAKER));
        assertThrows(IllegalArgumentException.class,
                () -> createUser.execute(new CreateUserCommand(
                        TENANT, "MAKER", "another123", Role.CHECKER)));
    }
}
