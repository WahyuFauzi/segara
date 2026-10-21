package io.segara.core.usecase.ledger;

import io.segara.core.port.AccountRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.Account;

import java.util.Objects;

public class GetAccount {

    private final AccountRepository accounts;

    public GetAccount(AccountRepository accounts) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
    }

    public Account execute(TenantId tenantId, AccountId accountId) {
        return accounts.findById(tenantId, accountId)
                .orElseThrow(() -> NotFoundException.of("account", accountId));
    }
}
