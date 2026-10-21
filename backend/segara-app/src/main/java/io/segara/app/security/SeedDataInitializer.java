package io.segara.app.security;

import io.segara.core.port.Clock;
import io.segara.core.port.PasswordHasher;
import io.segara.core.port.TenantRepository;
import io.segara.core.port.UserRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.identity.Role;
import io.segara.domain.identity.Tenant;
import io.segara.domain.identity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Seeds the demo tenant and one user per role when they are absent.
 *
 * <p>Postgres gets the same rows from Flyway {@code V3__auth.sql}; this runner
 * makes the H2 dev/test profile (Flyway disabled) work identically and is a
 * no-op once the rows exist.
 */
@Component
@ConditionalOnProperty(
        prefix = "segara.auth",
        name = "seed-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class SeedDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataInitializer.class);

    private static final TenantId TENANT_ID =
            TenantId.of("00000000-0000-0000-0000-000000000001");

    private final TenantRepository tenants;
    private final UserRepository users;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public SeedDataInitializer(
            TenantRepository tenants,
            UserRepository users,
            PasswordHasher passwordHasher,
            Clock clock) {
        this.tenants = tenants;
        this.users = users;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = clock.now();
        if (tenants.findById(TENANT_ID).isEmpty()) {
            tenants.save(Tenant.restore(TENANT_ID, "Segara Demo", now));
        }

        seed("admin", "admin123", Role.ADMIN,
                UserId.of("33333333-3333-3333-3333-333333333333"), now);
        seed("maker", "maker123", Role.MAKER,
                UserId.of("11111111-1111-1111-1111-111111111111"), now);
        seed("checker", "checker123", Role.CHECKER,
                UserId.of("22222222-2222-2222-2222-222222222222"), now);
    }

    private void seed(
            String username,
            String password,
            Role role,
            UserId userId,
            Instant now) {
        if (users.findByUsername(username).isPresent()) {
            return;
        }
        users.save(User.restore(
                userId,
                TENANT_ID,
                username,
                passwordHasher.hash(password),
                role,
                true,
                now,
                now));
        log.info("Seeded demo user '{}' with role {}", username, role);
    }
}
