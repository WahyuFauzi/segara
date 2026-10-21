package io.segara.domain.identity;

import io.segara.domain.common.TenantId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-10-19T00:00:00Z");

    @Test
    void createsAnActiveUserWithANormalizedUsername() {
        User user = User.create(TENANT, "  Maker.User  ", "$2a$10$hash", Role.MAKER, NOW);

        assertEquals("maker.user", user.username());
        assertEquals(Role.MAKER, user.role());
        assertTrue(user.active());
        assertEquals(NOW, user.createdAt());
        assertEquals(NOW, user.updatedAt());
        assertEquals(TENANT, user.tenantId());
    }

    @Test
    void rejectsBlankOrMalformedUsernames() {
        assertThrows(IllegalArgumentException.class,
                () -> User.create(TENANT, "  ", "$2a$10$hash", Role.MAKER, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> User.create(TENANT, "ab", "$2a$10$hash", Role.MAKER, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> User.create(TENANT, "bad name", "$2a$10$hash", Role.MAKER, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> User.create(TENANT, "bad@name", "$2a$10$hash", Role.MAKER, NOW));
    }

    @Test
    void rejectsBlankPasswordHashesAndMissingRoles() {
        assertThrows(IllegalArgumentException.class,
                () -> User.create(TENANT, "maker", " ", Role.MAKER, NOW));
        assertThrows(NullPointerException.class,
                () -> User.create(TENANT, "maker", "$2a$10$hash", null, NOW));
    }

    @Test
    void restoresAUserIncludingItsActiveFlag() {
        User restored = User.restore(
                io.segara.domain.common.UserId.random(),
                TENANT,
                "checker",
                "$2a$10$hash",
                Role.CHECKER,
                false,
                NOW,
                NOW);

        assertEquals("checker", restored.username());
        assertEquals(Role.CHECKER, restored.role());
        assertFalse(restored.active());
    }

    @Test
    void roleExposesSpringAuthorityNames() {
        assertEquals("ROLE_MAKER", Role.MAKER.authority());
        assertEquals("ROLE_CHECKER", Role.CHECKER.authority());
        assertEquals("ROLE_ADMIN", Role.ADMIN.authority());
    }
}
