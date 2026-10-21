package io.segara.core.usecase.ledger;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.JournalEntryRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.Account;
import io.segara.domain.money.Money;

import java.util.Objects;

/**
 * Derives an account balance by summing its ledger lines. There is no mutable
 * balance column anywhere in the system.
 */
public class GetAccountBalance {

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;

    public GetAccountBalance(AccountRepository accounts, JournalEntryRepository entries) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.entries = Objects.requireNonNull(entries, "journal entry repository");
    }

    public AccountBalance execute(TenantId tenantId, AccountId accountId) {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(accountId, "account id");

        Account account = accounts.findById(tenantId, accountId)
                .orElseThrow(() -> NotFoundException.of("account", accountId));

        Money balance = entries.findLines(tenantId, accountId).stream()
                .map(line -> line.amount())
                .reduce(Money.zero(account.asset()), Money::add);

        return new AccountBalance(account, balance);
    }
}
