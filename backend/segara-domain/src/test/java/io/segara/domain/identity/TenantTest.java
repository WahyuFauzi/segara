package io.segara.domain.identity;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TenantTest {

    private static final Instant NOW = Instant.parse("2026-10-19T00:00:00Z");

    @Test
    void createsATenantWithATrimmedName() {
        Tenant tenant = Tenant.create("  Segara Demo  ", NOW);

        assertEquals("Segara Demo", tenant.name());
        assertEquals(NOW, tenant.createdAt());
    }

    @Test
    void rejectsBlankNames() {
        assertThrows(IllegalArgumentException.class,
                () -> Tenant.create("  ", NOW));
    }
}
