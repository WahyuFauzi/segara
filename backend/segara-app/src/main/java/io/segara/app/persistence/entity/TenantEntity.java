package io.segara.app.persistence.entity;

import io.segara.domain.identity.Tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tenants")
public class TenantEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TenantEntity() {
    }

    public static TenantEntity from(Tenant tenant) {
        TenantEntity entity = new TenantEntity();
        entity.id = tenant.id().value();
        entity.name = tenant.name();
        entity.createdAt = tenant.createdAt();
        return entity;
    }

    public Tenant toDomain() {
        return Tenant.restore(
                io.segara.domain.common.TenantId.of(id),
                name,
                createdAt);
    }

    public UUID getId() {
        return id;
    }
}
