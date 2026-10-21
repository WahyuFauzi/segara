package io.segara.core.usecase;

import io.segara.core.port.ParsedPaymentBatch;
import io.segara.core.port.ParsedPaymentBatchLine;
import io.segara.core.port.PaymentBatchParser;
import io.segara.core.support.DirectTransactionRunner;
import io.segara.core.support.FixedClock;
import io.segara.core.support.InMemoryAccountRepository;
import io.segara.core.support.InMemoryIdempotencyStore;
import io.segara.core.support.InMemoryPaymentBatchRepository;
import io.segara.core.support.InMemoryPaymentRepository;
import io.segara.core.support.RecordingMetrics;
import io.segara.core.support.RecordingOutbox;
import io.segara.core.usecase.ledger.OpenAccount;
import io.segara.core.usecase.ledger.OpenAccountCommand;
import io.segara.core.usecase.payment.InitiatePayment;
import io.segara.core.usecase.payment.batch.GetPaymentBatch;
import io.segara.core.usecase.payment.batch.ImportPaymentBatch;
import io.segara.core.usecase.payment.batch.ImportPaymentBatchCommand;
import io.segara.core.usecase.payment.batch.ListPaymentBatches;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.ledger.Account;
import io.segara.domain.ledger.AccountType;
import io.segara.domain.money.Asset;
import io.segara.domain.payments.batch.PaymentBatch;
import io.segara.domain.payments.batch.PaymentBatchLine;
import io.segara.domain.payments.batch.PaymentBatchStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentBatchUseCaseTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final UserId MAKER = UserId.random();
    private static final Instant NOW = Instant.parse("2026-10-19T09:00:00Z");
    private static final byte[] CSV = "csv-bytes".getBytes();

    private InMemoryAccountRepository accounts;
    private InMemoryPaymentRepository payments;
    private InMemoryIdempotencyStore idempotency;
    private InMemoryPaymentBatchRepository batches;
    private RecordingOutbox outbox;
    private RecordingMetrics metrics;
    private FixedClock clock;
    private DirectTransactionRunner transactions;
    private InitiatePayment initiatePayment;
    private Account source;
    private Account destination;
    private Account secondDestination;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryAccountRepository();
        payments = new InMemoryPaymentRepository();
        idempotency = new InMemoryIdempotencyStore();
        batches = new InMemoryPaymentBatchRepository();
        outbox = new RecordingOutbox();
        metrics = new RecordingMetrics();
        clock = new FixedClock(NOW);
        transactions = new DirectTransactionRunner();

        OpenAccount openAccount = new OpenAccount(accounts, clock, transactions);
        initiatePayment = new InitiatePayment(
                accounts, payments, idempotency, outbox, clock, transactions, metrics);

        source = openAccount.execute(new OpenAccountCommand(
                TENANT, "Bulk source", AccountType.ASSET, Asset.USD));
        destination = openAccount.execute(new OpenAccountCommand(
                TENANT, "Bulk destination", AccountType.ASSET, Asset.USD));
        secondDestination = openAccount.execute(new OpenAccountCommand(
                TENANT, "Second destination", AccountType.ASSET, Asset.USD));
    }

    private ImportPaymentBatch useCase(ParsedPaymentBatch parsed) {
        PaymentBatchParser parser = content -> parsed;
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

    private ImportPaymentBatchCommand command() {
        return command(CSV);
    }

    private ImportPaymentBatchCommand command(byte[] content) {
        return new ImportPaymentBatchCommand(
                TENANT, source.id(), "payments.csv", MAKER, content);
    }

    private ParsedPaymentBatchLine valid(int row, AccountId destinationId, String amount) {
        return ParsedPaymentBatchLine.valid(
                row, destinationId.value(), new BigDecimal(amount), "Row " + row);
    }

    @Test
    void initiatesOnePaymentPerValidRowWithDeterministicKeys() {
        ParsedPaymentBatch parsed = new ParsedPaymentBatch(List.of(
                valid(1, destination.id(), "25.00"),
                valid(2, secondDestination.id(), "40.00")));

        PaymentBatch batch = useCase(parsed).execute(command());

        assertEquals(PaymentBatchStatus.PROCESSED, batch.status());
        assertEquals(2, batch.lineCount());
        assertEquals(2, batch.successCount());
        assertEquals(0, batch.failureCount());
        assertEquals(1, batches.size());
        assertEquals(2, payments.size());
        assertEquals(2, payments.findAll(TENANT).size());

        var first = payments.findByIdempotencyKey(
                TENANT, "bulk:" + batch.id() + ":row:1").orElseThrow();
        var second = payments.findByIdempotencyKey(
                TENANT, "bulk:" + batch.id() + ":row:2").orElseThrow();
        assertEquals("bulk:" + batch.id() + ":1", first.reference());
        assertEquals("bulk:" + batch.id() + ":2", second.reference());
        assertEquals(destination.id(), first.destinationAccountId());
        assertEquals(secondDestination.id(), second.destinationAccountId());
        assertEquals(MAKER, first.initiatedBy());
        assertEquals(2, batch.lines().stream()
                .filter(line -> line.result().isSucceeded()).count());
        assertTrue(batch.lines().stream()
                .allMatch(line -> line.result().paymentId() != null));

        assertTrue(outbox.events().stream()
                .anyMatch(event -> event.eventType().equals("payment_batch.imported")));
        assertEquals(1, metrics.count("segara.payment_batches", "outcome", "processed"));
        assertEquals(2, metrics.count("segara.payment_batch_rows", "outcome", "success"));
    }

    @Test
    void reimportingTheSameFileCreatesNoDuplicatePayments() {
        ParsedPaymentBatch parsed = new ParsedPaymentBatch(List.of(
                valid(1, destination.id(), "25.00")));
        ImportPaymentBatch importBatch = useCase(parsed);

        PaymentBatch first = importBatch.execute(command());
        PaymentBatch second = importBatch.execute(command());

        assertEquals(first.id(), second.id());
        assertEquals(1, batches.size());
        assertEquals(1, payments.size());
        assertEquals(1, outbox.events().stream()
                .filter(event -> event.eventType().equals("payment_batch.imported"))
                .count());
        assertEquals(PaymentBatchStatus.PROCESSED, second.status());
    }

    @Test
    void differentFileContentUsesADifferentBatch() {
        ImportPaymentBatch importBatch = useCase(new ParsedPaymentBatch(List.of(
                valid(1, destination.id(), "25.00"))));

        PaymentBatch first = importBatch.execute(command("file-a".getBytes()));
        PaymentBatch second = importBatch.execute(command("file-b".getBytes()));

        assertNotEquals(first.id(), second.id());
        assertEquals(2, batches.size());
        assertEquals(2, payments.size());
    }

    @Test
    void capturesParseErrorsAndPaymentFailuresPerRow() {
        Account usd = destination;
        Account eur = accounts.save(Account.open(
                TENANT, "EUR destination", AccountType.ASSET, Asset.EUR, NOW));
        AccountId missing = AccountId.random();

        ParsedPaymentBatch parsed = new ParsedPaymentBatch(List.of(
                valid(1, usd.id(), "25.00"),
                ParsedPaymentBatchLine.invalid(
                        2, null, null, "broken",
                        "line 3: invalid destinationAccountId 'nope' (expected a UUID)"),
                valid(3, missing, "10.00"),
                valid(4, eur.id(), "11.00")));

        PaymentBatch batch = useCase(parsed).execute(command());

        assertEquals(PaymentBatchStatus.PARTIAL_FAILURE, batch.status());
        assertEquals(4, batch.lineCount());
        assertEquals(1, batch.successCount());
        assertEquals(3, batch.failureCount());
        assertEquals(1, payments.size());

        PaymentBatchLine parseError = batch.line(2).orElseThrow();
        assertTrue(parseError.result().isFailed());
        assertTrue(parseError.result().error().contains("invalid destinationAccountId"));

        PaymentBatchLine missingDestination = batch.line(3).orElseThrow();
        assertTrue(missingDestination.result().isFailed());
        assertTrue(missingDestination.result().error().contains("not found"));
        assertNull(missingDestination.result().paymentId());

        PaymentBatchLine assetMismatch = batch.line(4).orElseThrow();
        assertTrue(assetMismatch.result().isFailed());
        assertTrue(assetMismatch.result().error().contains("same asset"));

        assertEquals(1, metrics.count("segara.payment_batches", "outcome", "partial_failure"));
        assertEquals(1, metrics.count("segara.payment_batch_rows", "outcome", "success"));
        assertEquals(3, metrics.count("segara.payment_batch_rows", "outcome", "failure"));
    }

    @Test
    void marksBatchFailedWhenEveryRowFails() {
        ParsedPaymentBatch parsed = new ParsedPaymentBatch(List.of(
                valid(1, AccountId.random(), "10.00")));

        PaymentBatch batch = useCase(parsed).execute(command());

        assertEquals(PaymentBatchStatus.FAILED, batch.status());
        assertEquals(0, batch.successCount());
        assertEquals(1, batch.failureCount());
        assertEquals(0, payments.size());
        assertEquals(1, metrics.count("segara.payment_batches", "outcome", "failed"));
    }

    @Test
    void supportsBatchQueries() {
        ParsedPaymentBatch parsed = new ParsedPaymentBatch(List.of(
                valid(1, destination.id(), "25.00")));
        PaymentBatch batch = useCase(parsed).execute(command());

        assertEquals(batch.id(), new GetPaymentBatch(batches)
                .execute(TENANT, batch.id()).id());
        assertEquals(1, new ListPaymentBatches(batches).execute(TENANT).size());
        assertNotNull(batch.createdAt());
        assertEquals(batch.createdAt(), batch.updatedAt());
    }
}
