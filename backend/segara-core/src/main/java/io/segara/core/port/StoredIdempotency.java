package io.segara.core.port;

import io.segara.domain.common.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * Persisted idempotency key. The request hash lets the API distinguish a safe
 * replay from a conflicting reuse of the same key.
 */
public record StoredIdempotency(
        TenantId tenantId,
        String idempotencyKey,
        String requestHash,
        String resourceType,
        String resourceId,
        Instant createdAt) {

    public StoredIdempotency {
        Objects.requireNonNull(tenantId, "tenant id");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotency key must not be blank");
        }
        Objects.requireNonNull(requestHash, "request hash");
        Objects.requireNonNull(resourceType, "resource type");
        Objects.requireNonNull(resourceId, "resource id");
        Objects.requireNonNull(createdAt, "created at");
    }
}
