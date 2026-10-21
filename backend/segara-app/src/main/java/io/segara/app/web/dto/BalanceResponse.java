package io.segara.app.web.dto;

import io.segara.core.usecase.ledger.AccountBalance;

import java.math.BigDecimal;

public record BalanceResponse(
        String accountId,
        String assetCode,
        int assetScale,
        BigDecimal amount) {

    public static BalanceResponse from(AccountBalance balance) {
        return new BalanceResponse(
                balance.account().id().toString(),
                balance.balance().asset().code(),
                balance.balance().asset().scale(),
                balance.balance().amount());
    }
}
