package io.segara.core.usecase.reconciliation;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.DomainEvent;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.ParsedStatement;
import io.segara.core.port.StatementParser;
import io.segara.core.port.StatementRepository;
import io.segara.core.port.TransactionRunner;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.Account;
import io.segara.domain.money.Money;
import io.segara.domain.reconciliation.statement.BankStatement;
import io.segara.domain.reconciliation.statement.StatementLine;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Parses an external statement, persists it with its lines, and appends a
 * {@code statement.imported} event in the same transaction.
 */
public class ImportStatement {

    private final AccountRepository accounts;
    private final StatementRepository statements;
    private final StatementParser parser;
    private final OutboxPort outbox;
    private final Clock clock;
    private final TransactionRunner transactions;

    public ImportStatement(
            AccountRepository accounts,
            StatementRepository statements,
            StatementParser parser,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.statements = Objects.requireNonNull(statements, "statement repository");
        this.parser = Objects.requireNonNull(parser, "statement parser");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
    }

    public BankStatement execute(ImportStatementCommand command) {
        Objects.requireNonNull(command, "command");
        return transactions.execute(() -> {
            Account account = accounts.findById(command.tenantId(), command.accountId())
                    .orElseThrow(() -> NotFoundException.of("account", command.accountId()));

            ParsedStatement parsed = parser.parse(command.content());
            LocalDate periodStart = command.periodStart() == null
                    ? parsed.periodStart()
                    : command.periodStart();
            LocalDate periodEnd = command.periodEnd() == null
                    ? parsed.periodEnd()
                    : command.periodEnd();

            Money openingBalance = Money.of(command.openingBalance(), account.asset());
            List<StatementLine> lines = parsed.lines().stream()
                    .map(line -> new StatementLine(
                            line.date(),
                            line.reference(),
                            Money.of(line.amount(), account.asset()),
                            line.description()))
                    .toList();

            Instant now = clock.now();
            BankStatement statement = BankStatement.imported(
                    command.tenantId(),
                    account.id(),
                    account.asset(),
                    periodStart,
                    periodEnd,
                    openingBalance,
                    command.sourceFilename(),
                    now,
                    lines);

            statements.save(statement);
            outbox.append(event(statement, now));
            return statement;
        });
    }

    private DomainEvent event(BankStatement statement, Instant now) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("statementId", statement.id().toString());
        payload.put("tenantId", statement.tenantId().toString());
        payload.put("accountId", statement.accountId().toString());
        payload.put("assetCode", statement.asset().code());
        payload.put("assetScale", statement.asset().scale());
        payload.put("periodStart", statement.periodStart().toString());
        payload.put("periodEnd", statement.periodEnd().toString());
        payload.put("openingBalance", statement.openingBalance().amount().toPlainString());
        payload.put("closingBalance", statement.closingBalance().amount().toPlainString());
        payload.put("lineCount", statement.lines().size());
        payload.put(
                "sourceFilename",
                statement.sourceFilename() == null ? "" : statement.sourceFilename());
        return new DomainEvent(
                "statement", statement.id().toString(), "statement.imported", payload, now);
    }
}
