package io.segara.app.persistence.entity;

import io.segara.core.port.StoredIdempotency;
import io.segara.domain.common.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "idempotency_keys",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_idempotency_tenant_key",
                columnNames = {"tenant_id", "idempotency_key"}))
public class IdempotencyKeyEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "resource_type", nullable = false, length = 64)
    private String resourceType;

    @Column(name = "resource_id", nullable = false, length = 64)
    private String resourceId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdempotencyKeyEntity() {
    }

    public static IdempotencyKeyEntity from(StoredIdempotency stored) {
        IdempotencyKeyEntity entity = new IdempotencyKeyEntity();
        entity.id = UUID.randomUUID();
        entity.tenantId = stored.tenantId().value();
        entity.idempotencyKey = stored.idempotencyKey();
        entity.requestHash = stored.requestHash();
        entity.resourceType = stored.resourceType();
        entity.resourceId = stored.resourceId();
        entity.createdAt = stored.createdAt();
        return entity;
    }

    public StoredIdempotency toDomain() {
        return new StoredIdempotency(
                new TenantId(tenantId),
                idempotencyKey,
                requestHash,
                resourceType,
                resourceId,
                createdAt);
    }
}
