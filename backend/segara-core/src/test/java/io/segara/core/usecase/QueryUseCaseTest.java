package io.segara.core.usecase;

import io.segara.core.support.InMemoryAccountRepository;
import io.segara.core.support.InMemoryJournalEntryRepository;
import io.segara.core.support.InMemoryPaymentBatchRepository;
import io.segara.core.support.InMemoryPaymentRepository;
import io.segara.core.support.InMemoryReconciliationRepository;
import io.segara.core.support.InMemoryStatementRepository;
import io.segara.core.support.InMemoryUserRepository;
import io.segara.core.usecase.auth.GetUser;
import io.segara.core.usecase.ledger.GetAccount;
import io.segara.core.usecase.ledger.GetJournalEntry;
import io.segara.core.usecase.ledger.ListAccounts;
import io.segara.core.usecase.payment.GetPayment;
import io.segara.core.usecase.payment.ListPayments;
import io.segara.core.usecase.payment.batch.GetPaymentBatch;
import io.segara.core.usecase.payment.batch.ListPaymentBatches;
import io.segara.core.usecase.reconciliation.GetReconciliation;
import io.segara.core.usecase.reconciliation.GetStatement;
import io.segara.core.usecase.reconciliation.ListStatements;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.identity.Role;
import io.segara.domain.identity.User;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.payments.PaymentOrder;
import io.segara.domain.payments.batch.PaymentBatch;
import io.segara.domain.payments.batch.PaymentBatchLine;
import io.segara.domain.reconciliation.ReconciliationResult;
import io.segara.domain.reconciliation.ReconciliationRun;
import io.segara.domain.reconciliation.statement.BankStatement;
import io.segara.domain.reconciliation.statement.StatementLine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueryUseCaseTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final TenantId OTHER_TENANT = TenantId.random();
    private static final Instant NOW = Instant.parse("2026-10-19T00:00:00Z");
    private static final LocalDate START = LocalDate.parse("2026-10-01");
    private static final LocalDate END = LocalDate.parse("2026-10-31");

    private InMemoryAccountRepository accounts;
    private InMemoryJournalEntryRepository entries;
    private InMemoryPaymentRepository payments;
    private InMemoryPaymentBatchRepository batches;
    private InMemoryStatementRepository statements;
    private InMemoryReconciliationRepository reconciliations;
    private InMemoryUserRepository users;

    private Account account;
    private JournalEntry entry;
    private PaymentOrder payment;
    private PaymentBatch batch;
    private BankStatement statement;
    private ReconciliationRun reconciliation;
    private User user;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryAccountRepository();
        entries = new InMemoryJournalEntryRepository();
        payments = new InMemoryPaymentRepository();
        batches = new InMemoryPaymentBatchRepository();
        statements = new InMemoryStatementRepository();
        reconciliations = new InMemoryReconciliationRepository();
        users = new InMemoryUserRepository();

        account = accounts.save(Account.open(
                TENANT, "Operating cash", AccountType.ASSET, Asset.USD, NOW));

        entry = entries.save(JournalEntry.post(
                TENANT,
                "Opening balance",
                "OB-1",
                NOW,
                List.of(
                        new LedgerLine(account.id(), Money.of("100.00", Asset.USD)),
                        new LedgerLine(AccountId.random(), Money.of("-100.00", Asset.USD)))));

        payment = payments.save(PaymentOrder.initiate(
                TENANT,
                account.id(),
                AccountId.random(),
                Money.of("10.00", Asset.USD),
                "Invoice 42",
                "idem-query-1",
                UserId.random(),
                NOW));

        PaymentBatchId batchId = PaymentBatchId.random();
        batch = batches.save(PaymentBatch.created(
                batchId,
                TENANT,
                "payments.csv",
                account.id(),
                UserId.random(),
                List.of(PaymentBatchLine.pending(
                        batchId, 1, AccountId.random(), new BigDecimal("5.00"), "row")),
                NOW));

        statement = statements.save(BankStatement.imported(
                TENANT,
                account.id(),
                Asset.USD,
                START,
                END,
                Money.zero(Asset.USD),
                "statement.csv",
                NOW,
                List.of(new StatementLine(
                        START.plusDays(1), "OB-1", Money.of("100.00", Asset.USD), "opening"))));

        reconciliation = reconciliations.save(ReconciliationRun.completed(
                TENANT,
                account.id(),
                statement.id(),
                Asset.USD,
                statement.periodStart(),
                statement.periodEnd(),
                new ReconciliationResult(
                        1, List.of(), List.of(), List.of(),
                        Money.of("100.00", Asset.USD),
                        Money.of("100.00", Asset.USD)),
                NOW));

        user = users.save(User.create(TENANT, "query-user", "hash", Role.MAKER, NOW));
    }

    @Test
    void findsEachAggregateById() {
        assertEquals(account, new GetAccount(accounts).execute(TENANT, account.id()));
        assertEquals(entry, new GetJournalEntry(entries).execute(TENANT, entry.id()));
        assertEquals(payment, new GetPayment(payments).execute(TENANT, payment.id()));
        assertEquals(batch, new GetPaymentBatch(batches).execute(TENANT, batch.id()));
        assertEquals(statement, new GetStatement(statements).execute(TENANT, statement.id()));
        assertEquals(reconciliation, new GetReconciliation(reconciliations)
                .execute(TENANT, reconciliation.id()));
        assertEquals(user, new GetUser(users).execute(TENANT, user.id()));
    }

    @Test
    void reportsNotFoundForUnknownIds() {
        assertNotFound(() -> new GetAccount(accounts).execute(TENANT, AccountId.random()));
        assertNotFound(() -> new GetJournalEntry(entries)
                .execute(TENANT, io.segara.domain.common.JournalEntryId.random()));
        assertNotFound(() -> new GetPayment(payments)
                .execute(TENANT, io.segara.domain.common.PaymentId.random()));
        assertNotFound(() -> new GetPaymentBatch(batches)
                .execute(TENANT, PaymentBatchId.random()));
        assertNotFound(() -> new GetStatement(statements)
                .execute(TENANT, StatementId.random()));
        assertNotFound(() -> new GetReconciliation(reconciliations)
                .execute(TENANT, io.segara.domain.common.ReconciliationId.random()));
        assertNotFound(() -> new GetUser(users)
                .execute(TENANT, UserId.random()));
    }

    @Test
    void enforcesTenantIsolation() {
        assertNotFound(() -> new GetAccount(accounts).execute(OTHER_TENANT, account.id()));
        assertNotFound(() -> new GetJournalEntry(entries).execute(OTHER_TENANT, entry.id()));
        assertNotFound(() -> new GetPayment(payments).execute(OTHER_TENANT, payment.id()));
        assertNotFound(() -> new GetPaymentBatch(batches).execute(OTHER_TENANT, batch.id()));
        assertNotFound(() -> new GetStatement(statements).execute(OTHER_TENANT, statement.id()));
        assertNotFound(() -> new GetReconciliation(reconciliations)
                .execute(OTHER_TENANT, reconciliation.id()));
        assertNotFound(() -> new GetUser(users).execute(OTHER_TENANT, user.id()));
    }

    @Test
    void listsReturnEmptyCollectionsForATenantWithoutData() {
        assertTrue(new ListAccounts(accounts).execute(OTHER_TENANT).isEmpty());
        assertTrue(new ListPayments(payments).execute(OTHER_TENANT).isEmpty());
        assertTrue(new ListPaymentBatches(batches).execute(OTHER_TENANT).isEmpty());
        assertTrue(new ListStatements(statements).execute(OTHER_TENANT).isEmpty());
    }

    @Test
    void listsReturnTheTenantsData() {
        assertEquals(List.of(account), new ListAccounts(accounts).execute(TENANT));
        assertEquals(List.of(payment), new ListPayments(payments).execute(TENANT));
        assertEquals(List.of(batch), new ListPaymentBatches(batches).execute(TENANT));
        assertEquals(List.of(statement), new ListStatements(statements).execute(TENANT));
    }

    @Test
    void notFoundMessagesIdentifyTheResource() {
        NotFoundException error = assertThrows(
                NotFoundException.class,
                () -> new GetAccount(accounts).execute(TENANT, AccountId.random()));

        assertTrue(error.getMessage().startsWith("account not found: "));
    }

    private static void assertNotFound(org.junit.jupiter.api.function.Executable executable) {
        assertThrows(NotFoundException.class, executable);
    }
}
