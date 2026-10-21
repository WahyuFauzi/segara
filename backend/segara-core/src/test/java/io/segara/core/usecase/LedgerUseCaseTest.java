package io.segara.core.usecase;

import io.segara.core.support.DirectTransactionRunner;
import io.segara.core.support.FixedClock;
import io.segara.core.port.MetricsPort;
import io.segara.core.support.InMemoryAccountRepository;
import io.segara.core.support.InMemoryJournalEntryRepository;
import io.segara.core.usecase.ledger.GetAccountBalance;
import io.segara.core.usecase.ledger.OpenAccount;
import io.segara.core.usecase.ledger.OpenAccountCommand;
import io.segara.core.usecase.ledger.PostJournalEntry;
import io.segara.core.usecase.ledger.PostJournalEntryCommand;
import io.segara.core.usecase.ledger.PostingLine;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.exceptions.UnbalancedEntryException;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LedgerUseCaseTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");

    private InMemoryJournalEntryRepository entries;
    private OpenAccount openAccount;
    private PostJournalEntry postEntry;
    private GetAccountBalance getBalance;

    @BeforeEach
    void setUp() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        entries = new InMemoryJournalEntryRepository();
        FixedClock clock = new FixedClock(Instant.parse("2026-10-19T00:00:00Z"));
        DirectTransactionRunner transactions = new DirectTransactionRunner();

        openAccount = new OpenAccount(accounts, clock, transactions);
        postEntry = new PostJournalEntry(accounts, entries, clock, transactions, MetricsPort.NOOP);
        getBalance = new GetAccountBalance(accounts, entries);
    }

    @Test
    void postsABalancedEntryAndDerivesBalances() {
        Account cash = openAccount.execute(new OpenAccountCommand(
                TENANT, "Cash", AccountType.ASSET, Asset.USD));
        Account equity = openAccount.execute(new OpenAccountCommand(
                TENANT, "Opening equity", AccountType.EQUITY, Asset.USD));

        postEntry.execute(new PostJournalEntryCommand(
                TENANT,
                "Opening balance",
                "OB-1",
                List.of(
                        new PostingLine(cash.id(), new BigDecimal("1000.00")),
                        new PostingLine(equity.id(), new BigDecimal("-1000.00")))));

        assertEquals(1, entries.size());
        assertEquals(new BigDecimal("1000.00"),
                getBalance.execute(TENANT, cash.id()).balance().amount());
        assertEquals(new BigDecimal("-1000.00"),
                getBalance.execute(TENANT, equity.id()).balance().amount());
    }

    @Test
    void rejectsAnUnbalancedEntry() {
        Account cash = openAccount.execute(new OpenAccountCommand(
                TENANT, "Cash", AccountType.ASSET, Asset.USD));
        Account equity = openAccount.execute(new OpenAccountCommand(
                TENANT, "Opening equity", AccountType.EQUITY, Asset.USD));

        assertThrows(UnbalancedEntryException.class, () -> postEntry.execute(
                new PostJournalEntryCommand(
                        TENANT,
                        "Broken",
                        null,
                        List.of(
                                new PostingLine(cash.id(), new BigDecimal("100.00")),
                                new PostingLine(equity.id(), new BigDecimal("-99.00"))))));

        assertEquals(0, entries.size());
    }

    @Test
    void rejectsPostingsToUnknownAccounts() {
        assertThrows(NotFoundException.class, () -> postEntry.execute(
                new PostJournalEntryCommand(
                        TENANT,
                        "Unknown account",
                        null,
                        List.of(
                                new PostingLine(AccountId.random(), new BigDecimal("1.00")),
                                new PostingLine(AccountId.random(), new BigDecimal("-1.00"))))));
    }
}
