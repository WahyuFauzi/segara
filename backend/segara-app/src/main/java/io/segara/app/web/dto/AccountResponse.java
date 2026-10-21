package io.segara.app.web.dto;

import io.segara.domain.ledger.Account;

import java.time.Instant;

public record AccountResponse(
        String id,
        String tenantId,
        String name,
        String type,
        String assetCode,
        int assetScale,
        Instant createdAt) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.id().toString(),
                account.tenantId().toString(),
                account.name(),
                account.type().name(),
                account.asset().code(),
                account.asset().scale(),
                account.createdAt());
    }
}
