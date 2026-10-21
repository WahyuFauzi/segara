package io.segara.domain.ledger;

import io.segara.domain.common.AccountId;
import io.segara.domain.money.Money;

import java.util.Objects;

/**
 * One side of a journal entry. A positive amount is a debit; a negative amount
 * is a credit.
 */
public record LedgerLine(AccountId accountId, Money amount) {

    public LedgerLine {
        Objects.requireNonNull(accountId, "account id");
        Objects.requireNonNull(amount, "amount");
        if (amount.isZero()) {
            throw new IllegalArgumentException("ledger line amount must not be zero");
        }
    }

    public boolean isDebit() {
        return amount.isPositive();
    }

    public boolean isCredit() {
        return amount.isNegative();
    }
}
