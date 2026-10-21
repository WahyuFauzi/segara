package io.segara.core.usecase.reconciliation;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.DomainEvent;
import io.segara.core.port.JournalEntryRepository;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.ReconciliationRepository;
import io.segara.core.port.StatementRepository;
import io.segara.core.port.TransactionRunner;
import io.segara.core.usecase.ledger.GetAccountBalance;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.StatementId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.LedgerPosting;
import io.segara.domain.reconciliation.ReconciliationResult;
import io.segara.domain.reconciliation.ReconciliationRun;
import io.segara.domain.reconciliation.StatementMatcher;
import io.segara.domain.reconciliation.statement.BankStatement;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reconciles one imported statement against the account's ledger postings for
 * the statement period. Matching is delegated to the pure domain matcher; the
 * run and its breaks are persisted with a
 * {@code reconciliation.completed} outbox event in one transaction.
 */
public class ReconcileStatement {

    private final AccountRepository accounts;
    private final StatementRepository statements;
    private final ReconciliationRepository reconciliations;
    private final JournalEntryRepository entries;
    private final GetAccountBalance getAccountBalance;
    private final OutboxPort outbox;
    private final Clock clock;
    private final TransactionRunner transactions;
    private final MetricsPort metrics;

    public ReconcileStatement(
            AccountRepository accounts,
            StatementRepository statements,
            ReconciliationRepository reconciliations,
            JournalEntryRepository entries,
            GetAccountBalance getAccountBalance,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.statements = Objects.requireNonNull(statements, "statement repository");
        this.reconciliations = Objects.requireNonNull(reconciliations, "reconciliation repository");
        this.entries = Objects.requireNonNull(entries, "journal entry repository");
        this.getAccountBalance = Objects.requireNonNull(getAccountBalance, "get account balance");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public ReconciliationRun execute(TenantId tenantId, StatementId statementId) {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(statementId, "statement id");
        return transactions.execute(() -> reconcile(tenantId, statementId, clock.now()));
    }

    /**
     * Reconciles the latest statement for an account whose period exactly
     * matches the requested period.
     */
    public ReconciliationRun execute(
            TenantId tenantId,
            AccountId accountId,
            LocalDate periodStart,
            LocalDate periodEnd) {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(accountId, "account id");
        Objects.requireNonNull(periodStart, "period start");
        Objects.requireNonNull(periodEnd, "period end");
        BankStatement statement = statements
                .findByAccountAndPeriod(tenantId, accountId, periodStart, periodEnd)
                .orElseThrow(() -> NotFoundException.of(
                        "statement for account",
                        accountId + " period " + periodStart + ".." + periodEnd));
        return execute(tenantId, statement.id());
    }

    private ReconciliationRun reconcile(
            TenantId tenantId, StatementId statementId, Instant now) {
        BankStatement statement = statements.findById(tenantId, statementId)
                .orElseThrow(() -> NotFoundException.of("statement", statementId));

        Account account = accounts.findById(tenantId, statement.accountId())
                .orElseThrow(() -> NotFoundException.of("account", statement.accountId()));

        Money ledgerBalance =
                getAccountBalance.execute(tenantId, account.id()).balance();

        List<LedgerPosting> postings = postingsFor(tenantId, account, statement);

        ReconciliationResult result = StatementMatcher.match(
                statement.lines(),
                postings,
                ledgerBalance,
                statement.closingBalance());

        ReconciliationRun run = ReconciliationRun.completed(
                tenantId,
                account.id(),
                statement.id(),
                account.asset(),
                statement.periodStart(),
                statement.periodEnd(),
                result,
                now);

        reconciliations.save(run);
        outbox.append(event(run, now));

        MetricsPort.Tag tenant = MetricsPort.Tag.of("tenant", tenantId.toString());
        MetricsPort.Tag asset = MetricsPort.Tag.of("asset", account.asset().code());
        metrics.counter("segara.reconciliations", tenant, asset);
        metrics.gauge("segara.reconciliations.breaks", result.breakCount(), tenant, asset);
        return run;
    }

    private List<LedgerPosting> postingsFor(
            TenantId tenantId, Account account, BankStatement statement) {
        Instant from = statement.periodStart().atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant to = statement.periodEnd()
                .plusDays(1)
                .atStartOfDay()
                .toInstant(ZoneOffset.UTC);

        List<LedgerPosting> postings = new ArrayList<>();
        for (JournalEntry entry : entries.findForAccount(tenantId, account.id(), from, to)) {
            LocalDate postingDate = entry.postedAt()
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate();
            for (LedgerLine line : entry.lines()) {
                if (line.accountId().equals(account.id())) {
                    postings.add(new LedgerPosting(
                            entry.id().toString(),
                            entry.reference(),
                            postingDate,
                            line.amount(),
                            entry.description()));
                }
            }
        }
        return List.copyOf(postings);
    }

    private DomainEvent event(ReconciliationRun run, Instant now) {
        ReconciliationResult result = run.result();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reconciliationId", run.id().toString());
        payload.put("tenantId", run.tenantId().toString());
        payload.put("accountId", run.accountId().toString());
        payload.put("statementId", run.statementId().toString());
        payload.put("assetCode", run.asset().code());
        payload.put("assetScale", run.asset().scale());
        payload.put("periodStart", run.periodStart().toString());
        payload.put("periodEnd", run.periodEnd().toString());
        payload.put("status", run.status().name());
        payload.put("matchedCount", result.matchedCount());
        payload.put("unmatchedStatementCount", result.unmatchedStatementCount());
        payload.put("unmatchedLedgerCount", result.unmatchedLedgerCount());
        payload.put("breakCount", result.breakCount());
        payload.put("ledgerClosingBalance", result.ledgerClosingBalance().amount().toPlainString());
        payload.put(
                "statementClosingBalance",
                result.statementClosingBalance().amount().toPlainString());
        payload.put("balanced", result.balanced());
        return new DomainEvent(
                "reconciliation", run.id().toString(), "reconciliation.completed", payload, now);
    }
}
