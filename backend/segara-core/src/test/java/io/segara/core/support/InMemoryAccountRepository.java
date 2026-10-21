package io.segara.core.support;

import io.segara.core.port.AccountRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryAccountRepository implements AccountRepository {

    private final Map<AccountId, Account> accounts = new LinkedHashMap<>();

    @Override
    public Account save(Account account) {
        accounts.put(account.id(), account);
        return account;
    }

    @Override
    public Optional<Account> findById(TenantId tenantId, AccountId accountId) {
        return Optional.ofNullable(accounts.get(accountId))
                .filter(account -> account.tenantId().equals(tenantId));
    }

    @Override
    public List<Account> findAll(TenantId tenantId) {
        return accounts.values().stream()
                .filter(account -> account.tenantId().equals(tenantId))
                .toList();
    }
}
