package io.segara.domain.ledger;

/**
 * Accounting classification. The normal balance tells reporting which side
 * (debit or credit) increases the account.
 */
public enum AccountType {

    ASSET(NormalBalance.DEBIT),
    LIABILITY(NormalBalance.CREDIT),
    EQUITY(NormalBalance.CREDIT),
    REVENUE(NormalBalance.CREDIT),
    EXPENSE(NormalBalance.DEBIT);

    private final NormalBalance normalBalance;

    AccountType(NormalBalance normalBalance) {
        this.normalBalance = normalBalance;
    }

    public NormalBalance normalBalance() {
        return normalBalance;
    }

    public boolean isDebitNormal() {
        return normalBalance == NormalBalance.DEBIT;
    }
}
