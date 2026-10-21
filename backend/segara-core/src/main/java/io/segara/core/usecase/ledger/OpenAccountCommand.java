package io.segara.core.usecase.ledger;

import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;

import java.util.Objects;

public record OpenAccountCommand(
        TenantId tenantId,
        String name,
        AccountType type,
        Asset asset) {

    public OpenAccountCommand {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "account type");
        Objects.requireNonNull(asset, "asset");
    }
}
