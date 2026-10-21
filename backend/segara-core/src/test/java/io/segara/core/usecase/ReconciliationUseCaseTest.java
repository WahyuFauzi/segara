package io.segara.core.usecase;

import io.segara.core.support.DirectTransactionRunner;
import io.segara.core.support.FixedClock;
import io.segara.core.port.MetricsPort;
import io.segara.core.support.InMemoryAccountRepository;
import io.segara.core.support.InMemoryJournalEntryRepository;
import io.segara.core.support.InMemoryReconciliationRepository;
import io.segara.core.support.InMemoryStatementRepository;
import io.segara.core.support.RecordingOutbox;
import io.segara.core.port.ParsedStatement;
import io.segara.core.port.ParsedStatementLine;
import io.segara.core.usecase.ledger.GetAccountBalance;
import io.segara.core.usecase.ledger.OpenAccount;
import io.segara.core.usecase.ledger.OpenAccountCommand;
import io.segara.core.usecase.ledger.PostJournalEntry;
import io.segara.core.usecase.ledger.PostJournalEntryCommand;
import io.segara.core.usecase.ledger.PostingLine;
import io.segara.core.usecase.reconciliation.GetReconciliation;
import io.segara.core.usecase.reconciliation.GetStatement;
import io.segara.core.usecase.reconciliation.ImportStatement;
import io.segara.core.usecase.reconciliation.ImportStatementCommand;
import io.segara.core.usecase.reconciliation.ListStatements;
import io.segara.core.usecase.reconciliation.ReconcileStatement;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;
import io.segara.domain.reconciliation.ReconciliationBreakType;
import io.segara.domain.reconciliation.ReconciliationRun;
import io.segara.domain.reconciliation.statement.BankStatement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReconciliationUseCaseTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final LocalDate DAY = LocalDate.parse("2026-10-19");

    private InMemoryStatementRepository statements;
    private InMemoryReconciliationRepository reconciliations;
    private RecordingOutbox outbox;
    private ImportStatement importStatement;
    private ReconcileStatement reconcileStatement;
    private Account cash;

    @BeforeEach
    void setUp() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        InMemoryJournalEntryRepository entries = new InMemoryJournalEntryRepository();
        statements = new InMemoryStatementRepository();
        reconciliations = new InMemoryReconciliationRepository();
        outbox = new RecordingOutbox();
        FixedClock clock = new FixedClock(Instant.parse("2026-10-19T09:00:00Z"));
        DirectTransactionRunner transactions = new DirectTransactionRunner();

        OpenAccount openAccount = new OpenAccount(accounts, clock, transactions);
        PostJournalEntry postEntry = new PostJournalEntry(accounts, entries, clock, transactions, MetricsPort.NOOP);
        GetAccountBalance getBalance = new GetAccountBalance(accounts, entries);

        importStatement = new ImportStatement(
                accounts,
                statements,
                content -> new ParsedStatement(
                        List.of(
                                new ParsedStatementLine(DAY, "OB-1", new BigDecimal("1000.00"), "Opening"),
                                new ParsedStatementLine(DAY, "PAY-1", new BigDecimal("-150.00"), "Payment"),
                                new ParsedStatementLine(DAY, "IN-1", new BigDecimal("50.00"), "Interest"),
                                new ParsedStatementLine(DAY, "BANK-FEE", new BigDecimal("-25.00"), "Fee")),
                        DAY,
                        DAY),
                outbox,
                clock,
                transactions);

        reconcileStatement = new ReconcileStatement(
                accounts,
                statements,
                reconciliations,
                entries,
                getBalance,
                outbox,
                clock,
                transactions,
                MetricsPort.NOOP);

        cash = openAccount.execute(new OpenAccountCommand(
                TENANT, "Cash", AccountType.ASSET, Asset.USD));
        Account equity = openAccount.execute(new OpenAccountCommand(
                TENANT, "Equity", AccountType.EQUITY, Asset.USD));
        Account expense = openAccount.execute(new OpenAccountCommand(
                TENANT, "Expense", AccountType.EXPENSE, Asset.USD));
        Account income = openAccount.execute(new OpenAccountCommand(
                TENANT, "Income", AccountType.REVENUE, Asset.USD));

        postEntry.execute(new PostJournalEntryCommand(
                TENANT, "Opening", "OB-1",
                List.of(
                        new PostingLine(cash.id(), new BigDecimal("1000.00")),
                        new PostingLine(equity.id(), new BigDecimal("-1000.00")))));
        postEntry.execute(new PostJournalEntryCommand(
                TENANT, "Payment", "PAY-1",
                List.of(
                        new PostingLine(cash.id(), new BigDecimal("-150.00")),
                        new PostingLine(expense.id(), new BigDecimal("150.00")))));
        postEntry.execute(new PostJournalEntryCommand(
                TENANT, "Interest", "IN-1",
                List.of(
                        new PostingLine(cash.id(), new BigDecimal("50.00")),
                        new PostingLine(income.id(), new BigDecimal("-50.00")))));
        postEntry.execute(new PostJournalEntryCommand(
                TENANT, "Unmatched ledger posting", "INTEREST",
                List.of(
                        new PostingLine(cash.id(), new BigDecimal("10.00")),
                        new PostingLine(income.id(), new BigDecimal("-10.00")))));
    }

    private BankStatement importSample() {
        return importStatement.execute(new ImportStatementCommand(
                TENANT,
                cash.id(),
                null,
                null,
                null,
                "october.csv",
                "date,reference,amount,description".getBytes()));
    }

    @Test
    void importsAStatementAndEmitsAnOutboxEvent() {
        BankStatement statement = importSample();

        assertEquals(1, statements.size());
        assertEquals(new BigDecimal("875.00"), statement.closingBalance().amount());
        assertEquals(4, statement.lines().size());
        assertEquals("statement.imported", outbox.events().get(0).eventType());
        assertEquals(statement.id().toString(), outbox.events().get(0).aggregateId());

        assertEquals(statement.id(), new GetStatement(statements)
                .execute(TENANT, statement.id()).id());
        assertEquals(1, new ListStatements(statements).execute(TENANT).size());
    }

    @Test
    void reconcilesMatchedAndUnmatchedLinesAndBalanceBreak() {
        BankStatement statement = importSample();

        ReconciliationRun run = reconcileStatement.execute(TENANT, statement.id());

        assertEquals(3, run.result().matchedCount());
        assertEquals(1, run.result().unmatchedStatementCount());
        assertEquals(1, run.result().unmatchedLedgerCount());
        assertEquals(new BigDecimal("910.00"),
                run.result().ledgerClosingBalance().amount());
        assertEquals(new BigDecimal("875.00"),
                run.result().statementClosingBalance().amount());
        assertEquals(3, run.result().breakCount());
        assertTrue(run.result().breaks().stream().anyMatch(b ->
                b.type() == ReconciliationBreakType.UNMATCHED_STATEMENT));
        assertTrue(run.result().breaks().stream().anyMatch(b ->
                b.type() == ReconciliationBreakType.UNMATCHED_LEDGER));
        assertTrue(run.result().breaks().stream().anyMatch(b ->
                b.type() == ReconciliationBreakType.BALANCE_MISMATCH));

        assertEquals(1, reconciliations.size());
        assertEquals("reconciliation.completed", outbox.events().get(1).eventType());
        assertEquals(run.id(), new GetReconciliation(reconciliations)
                .execute(TENANT, run.id()).id());
    }

    @Test
    void reconcilesByAccountAndStatementPeriod() {
        BankStatement statement = importSample();

        ReconciliationRun run = reconcileStatement.execute(TENANT, cash.id(), DAY, DAY);

        assertEquals(statement.id(), run.statementId());
        assertEquals(3, run.result().matchedCount());
        assertEquals(1, reconciliations.size());
    }
}
