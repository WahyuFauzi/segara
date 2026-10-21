package io.segara.core.usecase.ledger;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.JournalEntryRepository;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.TransactionRunner;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;
import io.segara.domain.money.Money;

import java.util.List;
import java.util.Objects;

public class PostJournalEntry {

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;
    private final Clock clock;
    private final TransactionRunner transactions;
    private final MetricsPort metrics;

    public PostJournalEntry(
            AccountRepository accounts,
            JournalEntryRepository entries,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.entries = Objects.requireNonNull(entries, "journal entry repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public JournalEntry execute(PostJournalEntryCommand command) {
        Objects.requireNonNull(command, "command");
        MetricsPort.Tag tenant = MetricsPort.Tag.of("tenant", command.tenantId().toString());
        return metrics.time("segara.journal.post.duration", () -> transactions.execute(() -> {
            List<LedgerLine> lines = command.lines().stream()
                    .map(line -> toLedgerLine(command, line))
                    .toList();

            JournalEntry entry = JournalEntry.post(
                    command.tenantId(),
                    command.description(),
                    command.reference(),
                    clock.now(),
                    lines);
            JournalEntry saved = entries.save(entry);
            metrics.counter("segara.journal.posts", tenant);
            return saved;
        }), tenant);
    }

    private LedgerLine toLedgerLine(PostJournalEntryCommand command, PostingLine line) {
        Account account = accounts.findById(command.tenantId(), line.accountId())
                .orElseThrow(() -> NotFoundException.of("account", line.accountId()));
        Money amount = Money.of(line.amount(), account.asset());
        return new LedgerLine(account.id(), amount);
    }
}
