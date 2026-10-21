package io.segara.core.usecase.ledger;

import io.segara.core.port.AccountRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;

import java.util.List;
import java.util.Objects;

public class ListAccounts {

    private final AccountRepository accounts;

    public ListAccounts(AccountRepository accounts) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
    }

    public List<Account> execute(TenantId tenantId) {
        return accounts.findAll(tenantId);
    }
}
