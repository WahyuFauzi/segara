package io.segara.core.usecase.ledger;

import io.segara.domain.ledger.Account;
import io.segara.domain.money.Money;

import java.util.Objects;

/**
 * Derived balance. Positive means a net debit position in the account's asset.
 */
public record AccountBalance(Account account, Money balance) {

    public AccountBalance {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(balance, "balance");
    }
}
