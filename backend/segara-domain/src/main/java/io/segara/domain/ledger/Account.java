package io.segara.domain.ledger;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.money.Asset;

import java.time.Instant;
import java.util.Objects;

/**
 * A tenant-scoped ledger account holding a single asset.
 */
public final class Account {

    private final AccountId id;
    private final TenantId tenantId;
    private final String name;
    private final AccountType type;
    private final Asset asset;
    private final Instant createdAt;

    private Account(
            AccountId id,
            TenantId tenantId,
            String name,
            AccountType type,
            Asset asset,
            Instant createdAt) {
        this.id = Objects.requireNonNull(id, "account id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.type = Objects.requireNonNull(type, "account type");
        this.asset = Objects.requireNonNull(asset, "asset");
        this.createdAt = Objects.requireNonNull(createdAt, "created at");
        this.name = requireName(name);
    }

    public static Account open(
            TenantId tenantId,
            String name,
            AccountType type,
            Asset asset,
            Instant createdAt) {
        return new Account(AccountId.random(), tenantId, name, type, asset, createdAt);
    }

    public static Account restore(
            AccountId id,
            TenantId tenantId,
            String name,
            AccountType type,
            Asset asset,
            Instant createdAt) {
        return new Account(id, tenantId, name, type, asset, createdAt);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("account name must not be blank");
        }
        return name.trim();
    }

    public AccountId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public String name() {
        return name;
    }

    public AccountType type() {
        return type;
    }

    public Asset asset() {
        return asset;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
