package io.segara.core.port;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;

import java.util.List;
import java.util.Optional;

public interface AccountRepository {

    Account save(Account account);

    Optional<Account> findById(TenantId tenantId, AccountId accountId);

    List<Account> findAll(TenantId tenantId);
}
