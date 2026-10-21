package io.segara.app.persistence.entity;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class AccountEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 32)
    private AccountType type;

    @Column(name = "asset_code", nullable = false, length = 16)
    private String assetCode;

    @Column(name = "asset_scale", nullable = false)
    private int assetScale;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AccountEntity() {
    }

    public static AccountEntity from(Account account) {
        AccountEntity entity = new AccountEntity();
        entity.id = account.id().value();
        entity.tenantId = account.tenantId().value();
        entity.name = account.name();
        entity.type = account.type();
        entity.assetCode = account.asset().code();
        entity.assetScale = account.asset().scale();
        entity.createdAt = account.createdAt();
        return entity;
    }

    public Account toDomain() {
        return Account.restore(
                new AccountId(id),
                new TenantId(tenantId),
                name,
                type,
                new Asset(assetCode, assetScale),
                createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }
}
