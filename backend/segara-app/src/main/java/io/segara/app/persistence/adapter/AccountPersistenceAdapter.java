package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.AccountEntity;
import io.segara.app.persistence.repository.AccountJpaRepository;
import io.segara.core.port.AccountRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class AccountPersistenceAdapter implements AccountRepository {

    private final AccountJpaRepository repository;

    public AccountPersistenceAdapter(AccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Account save(Account account) {
        return repository.save(AccountEntity.from(account)).toDomain();
    }

    @Override
    public Optional<Account> findById(TenantId tenantId, AccountId accountId) {
        return repository
                .findByTenantIdAndId(tenantId.value(), accountId.value())
                .map(AccountEntity::toDomain);
    }

    @Override
    public List<Account> findAll(TenantId tenantId) {
        return repository.findByTenantIdOrderByNameAsc(tenantId.value()).stream()
                .map(AccountEntity::toDomain)
                .toList();
    }
}
