package io.segara.core.usecase.ledger;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.TransactionRunner;
import io.segara.domain.ledger.Account;

import java.util.Objects;

public class OpenAccount {

    private final AccountRepository accounts;
    private final Clock clock;
    private final TransactionRunner transactions;

    public OpenAccount(AccountRepository accounts, Clock clock, TransactionRunner transactions) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
    }

    public Account execute(OpenAccountCommand command) {
        Objects.requireNonNull(command, "command");
        return transactions.execute(() -> {
            Account account = Account.open(
                    command.tenantId(),
                    command.name(),
                    command.type(),
                    command.asset(),
                    clock.now());
            return accounts.save(account);
        });
    }
}
