package io.segara.app.config;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.IdempotencyStore;
import io.segara.core.port.JournalEntryRepository;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.PasswordHasher;
import io.segara.core.port.PaymentBatchParser;
import io.segara.core.port.PaymentBatchRepository;
import io.segara.core.port.PaymentRepository;
import io.segara.core.port.ReconciliationRepository;
import io.segara.core.port.SettlementRail;
import io.segara.core.port.StatementParser;
import io.segara.core.port.StatementRepository;
import io.segara.core.port.TokenService;
import io.segara.core.port.TransactionRunner;
import io.segara.core.port.UserRepository;
import io.segara.core.usecase.auth.Authenticate;
import io.segara.core.usecase.auth.CreateUser;
import io.segara.core.usecase.auth.GetUser;
import io.segara.core.usecase.ledger.GetAccount;
import io.segara.core.usecase.ledger.GetAccountBalance;
import io.segara.core.usecase.ledger.GetJournalEntry;
import io.segara.core.usecase.ledger.ListAccountEntries;
import io.segara.core.usecase.ledger.ListAccounts;
import io.segara.core.usecase.ledger.OpenAccount;
import io.segara.core.usecase.ledger.PostJournalEntry;
import io.segara.core.usecase.payment.ApprovePayment;
import io.segara.core.usecase.payment.GetPayment;
import io.segara.core.usecase.payment.InitiatePayment;
import io.segara.core.usecase.payment.ListPayments;
import io.segara.core.usecase.payment.RejectPayment;
import io.segara.core.usecase.payment.SettlePayment;
import io.segara.core.usecase.payment.batch.GetPaymentBatch;
import io.segara.core.usecase.payment.batch.ImportPaymentBatch;
import io.segara.core.usecase.payment.batch.ListPaymentBatches;
import io.segara.core.usecase.reconciliation.GetReconciliation;
import io.segara.core.usecase.reconciliation.GetStatement;
import io.segara.core.usecase.reconciliation.ImportStatement;
import io.segara.core.usecase.reconciliation.ListStatements;
import io.segara.core.usecase.reconciliation.ReconcileStatement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UseCaseConfiguration {

    @Bean
    public Authenticate authenticate(
            UserRepository users,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            MetricsPort metrics) {
        return new Authenticate(users, passwordHasher, tokenService, metrics);
    }

    @Bean
    public CreateUser createUser(
            UserRepository users,
            PasswordHasher passwordHasher,
            Clock clock,
            TransactionRunner transactions) {
        return new CreateUser(users, passwordHasher, clock, transactions);
    }

    @Bean
    public GetUser getUser(UserRepository users) {
        return new GetUser(users);
    }

    @Bean
    public OpenAccount openAccount(
            AccountRepository accounts, Clock clock, TransactionRunner transactions) {
        return new OpenAccount(accounts, clock, transactions);
    }

    @Bean
    public PostJournalEntry postJournalEntry(
            AccountRepository accounts,
            JournalEntryRepository entries,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new PostJournalEntry(accounts, entries, clock, transactions, metrics);
    }

    @Bean
    public GetAccountBalance getAccountBalance(
            AccountRepository accounts, JournalEntryRepository entries) {
        return new GetAccountBalance(accounts, entries);
    }

    @Bean
    public GetAccount getAccount(AccountRepository accounts) {
        return new GetAccount(accounts);
    }

    @Bean
    public ListAccounts listAccounts(AccountRepository accounts) {
        return new ListAccounts(accounts);
    }

    @Bean
    public ListAccountEntries listAccountEntries(
            AccountRepository accounts, JournalEntryRepository entries) {
        return new ListAccountEntries(accounts, entries);
    }

    @Bean
    public GetJournalEntry getJournalEntry(JournalEntryRepository entries) {
        return new GetJournalEntry(entries);
    }

    @Bean
    public InitiatePayment initiatePayment(
            AccountRepository accounts,
            PaymentRepository payments,
            IdempotencyStore idempotencyStore,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new InitiatePayment(
                accounts, payments, idempotencyStore, outbox, clock, transactions, metrics);
    }

    @Bean
    public ApprovePayment approvePayment(
            PaymentRepository payments,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new ApprovePayment(payments, outbox, clock, transactions, metrics);
    }

    @Bean
    public RejectPayment rejectPayment(
            PaymentRepository payments,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new RejectPayment(payments, outbox, clock, transactions, metrics);
    }

    @Bean
    public SettlePayment settlePayment(
            PaymentRepository payments,
            SettlementRail settlementRail,
            PostJournalEntry postJournalEntry,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new SettlePayment(
                payments, settlementRail, postJournalEntry, outbox, clock, transactions, metrics);
    }

    @Bean
    public GetPayment getPayment(PaymentRepository payments) {
        return new GetPayment(payments);
    }

    @Bean
    public ListPayments listPayments(PaymentRepository payments) {
        return new ListPayments(payments);
    }

    @Bean
    public ImportPaymentBatch importPaymentBatch(
            AccountRepository accounts,
            PaymentBatchRepository batches,
            PaymentBatchParser parser,
            InitiatePayment initiatePayment,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new ImportPaymentBatch(
                accounts,
                batches,
                parser,
                initiatePayment,
                outbox,
                clock,
                transactions,
                metrics);
    }

    @Bean
    public GetPaymentBatch getPaymentBatch(PaymentBatchRepository batches) {
        return new GetPaymentBatch(batches);
    }

    @Bean
    public ListPaymentBatches listPaymentBatches(PaymentBatchRepository batches) {
        return new ListPaymentBatches(batches);
    }

    @Bean
    public ImportStatement importStatement(
            AccountRepository accounts,
            StatementRepository statements,
            StatementParser parser,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions) {
        return new ImportStatement(accounts, statements, parser, outbox, clock, transactions);
    }

    @Bean
    public ReconcileStatement reconcileStatement(
            AccountRepository accounts,
            StatementRepository statements,
            ReconciliationRepository reconciliations,
            JournalEntryRepository entries,
            GetAccountBalance getAccountBalance,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        return new ReconcileStatement(
                accounts,
                statements,
                reconciliations,
                entries,
                getAccountBalance,
                outbox,
                clock,
                transactions,
                metrics);
    }

    @Bean
    public GetStatement getStatement(StatementRepository statements) {
        return new GetStatement(statements);
    }

    @Bean
    public ListStatements listStatements(StatementRepository statements) {
        return new ListStatements(statements);
    }

    @Bean
    public GetReconciliation getReconciliation(
            ReconciliationRepository reconciliations) {
        return new GetReconciliation(reconciliations);
    }
}
