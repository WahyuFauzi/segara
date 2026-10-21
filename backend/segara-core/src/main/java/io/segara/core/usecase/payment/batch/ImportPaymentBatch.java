package io.segara.core.usecase.payment.batch;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.DomainEvent;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.ParsedPaymentBatch;
import io.segara.core.port.ParsedPaymentBatchLine;
import io.segara.core.port.PaymentBatchParser;
import io.segara.core.port.PaymentBatchRepository;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.TransactionRunner;
import io.segara.core.usecase.payment.InitiatePayment;
import io.segara.core.usecase.payment.InitiatePaymentCommand;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.ConcurrentIdempotencyException;
import io.segara.domain.exceptions.DuplicateIdempotencyKeyException;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.exceptions.InsufficientFundsException;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.exceptions.UnbalancedEntryException;
import io.segara.domain.ledger.Account;
import io.segara.domain.payments.PaymentOrder;
import io.segara.domain.payments.batch.PaymentBatch;
import io.segara.domain.payments.batch.PaymentBatchLine;
import io.segara.domain.payments.batch.PaymentBatchLineResult;
import io.segara.domain.payments.batch.PaymentBatchStatus;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Imports a CSV payment batch and initiates one payment per valid row.
 *
 * <p>Each row goes through {@link InitiatePayment}, so idempotency, validation,
 * outbox events and metrics for money movement stay in one place. Batch and
 * line records are persisted once at the end, atomically with the
 * {@code payment_batch.imported} event; individual payments commit in their own
 * transactions.
 *
 * <p>The batch id is derived from tenant + source account + file content. That
 * makes the per-row idempotency keys
 * {@code bulk:<batchId>:row:<rowIndex>} stable across re-imports of the same
 * file, so a retried upload can never create duplicate payments.
 */
public class ImportPaymentBatch {

    private static final String BATCH_METRIC = "segara.payment_batches";
    private static final String ROW_METRIC = "segara.payment_batch_rows";
    private static final int MAX_ERROR_LENGTH = 1000;

    private final AccountRepository accounts;
    private final PaymentBatchRepository batches;
    private final PaymentBatchParser parser;
    private final InitiatePayment initiatePayment;
    private final OutboxPort outbox;
    private final Clock clock;
    private final TransactionRunner transactions;
    private final MetricsPort metrics;

    public ImportPaymentBatch(
            AccountRepository accounts,
            PaymentBatchRepository batches,
            PaymentBatchParser parser,
            InitiatePayment initiatePayment,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.batches = Objects.requireNonNull(batches, "payment batch repository");
        this.parser = Objects.requireNonNull(parser, "payment batch parser");
        this.initiatePayment = Objects.requireNonNull(initiatePayment, "initiate payment");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public PaymentBatch execute(ImportPaymentBatchCommand command) {
        Objects.requireNonNull(command, "command");

        Account source = accounts.findById(command.tenantId(), command.sourceAccountId())
                .orElseThrow(() -> NotFoundException.of(
                        "source account", command.sourceAccountId()));

        PaymentBatchId batchId = deterministicBatchId(
                command.tenantId(), source.id(), command.content());

        Optional<PaymentBatch> existing = batches.findById(command.tenantId(), batchId);
        if (existing.isPresent()) {
            // Same tenant + source + file content was already imported. The
            // batch and its payments are immutable from the caller's point of
            // view, so returning it makes the upload idempotent.
            return existing.get();
        }

        ParsedPaymentBatch parsed = parser.parse(command.content());
        Instant now = clock.now();
        PaymentBatch batch = PaymentBatch.created(
                batchId,
                command.tenantId(),
                command.fileName(),
                source.id(),
                command.uploadedBy(),
                toLines(batchId, parsed),
                now);

        processLines(batch);
        batch.complete(clock.now());

        PaymentBatch saved = transactions.execute(() -> {
            PaymentBatch persisted = batches.save(batch);
            outbox.append(event(persisted, persisted.updatedAt()));
            return persisted;
        });
        recordMetrics(saved);
        return saved;
    }

    private List<PaymentBatchLine> toLines(
            PaymentBatchId batchId, ParsedPaymentBatch parsed) {
        List<PaymentBatchLine> lines = new ArrayList<>();
        for (ParsedPaymentBatchLine line : parsed.lines()) {
            AccountId destination =
                    line.destinationAccountId() == null
                            ? null
                            : new AccountId(line.destinationAccountId());
            if (line.error() != null) {
                lines.add(PaymentBatchLine.failed(
                        batchId,
                        line.rowIndex(),
                        destination,
                        line.amount(),
                        line.description(),
                        line.error()));
            } else {
                lines.add(PaymentBatchLine.pending(
                        batchId,
                        line.rowIndex(),
                        destination,
                        line.amount(),
                        line.description()));
            }
        }
        return lines;
    }

    private void processLines(PaymentBatch batch) {
        for (PaymentBatchLine line : batch.lines()) {
            if (!line.result().isPending()) {
                continue;
            }
            PaymentBatchLineResult result = initiate(batch, line);
            batch.recordResult(line.rowIndex(), result, clock.now());
        }
    }

    private PaymentBatchLineResult initiate(PaymentBatch batch, PaymentBatchLine line) {
        try {
            PaymentOrder payment = initiatePayment.execute(new InitiatePaymentCommand(
                    batch.tenantId(),
                    batch.sourceAccountId(),
                    line.destinationAccountId(),
                    line.amount(),
                    reference(batch.id(), line.rowIndex()),
                    idempotencyKey(batch.id(), line.rowIndex()),
                    batch.uploadedBy()));
            return PaymentBatchLineResult.succeeded(payment.id());
        } catch (RuntimeException ex) {
            return PaymentBatchLineResult.failed(reason(ex));
        }
    }

    private static String idempotencyKey(PaymentBatchId batchId, int rowIndex) {
        return "bulk:" + batchId + ":row:" + rowIndex;
    }

    private static String reference(PaymentBatchId batchId, int rowIndex) {
        return "bulk:" + batchId + ":" + rowIndex;
    }

    private static String reason(RuntimeException ex) {
        if (!(ex instanceof NotFoundException)
                && !(ex instanceof IllegalArgumentException)
                && !(ex instanceof DuplicateIdempotencyKeyException)
                && !(ex instanceof ConcurrentIdempotencyException)
                && !(ex instanceof IllegalStateTransitionException)
                && !(ex instanceof InsufficientFundsException)
                && !(ex instanceof UnbalancedEntryException)) {
            // Never surface driver/infrastructure messages (SQL, host names,
            // stack details) in a per-row API response.
            return "payment initiation failed (" + ex.getClass().getSimpleName() + ")";
        }
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            message = ex.getClass().getSimpleName();
        }
        message = message.trim();
        return message.length() <= MAX_ERROR_LENGTH
                ? message
                : message.substring(0, MAX_ERROR_LENGTH);
    }

    private void recordMetrics(PaymentBatch batch) {
        MetricsPort.Tag tenant =
                MetricsPort.Tag.of("tenant", batch.tenantId().toString());
        metrics.counter(
                BATCH_METRIC,
                tenant,
                MetricsPort.Tag.of("outcome", outcome(batch.status())));
        for (PaymentBatchLine line : batch.lines()) {
            String rowOutcome = line.result().isSucceeded() ? "success" : "failure";
            metrics.counter(ROW_METRIC, tenant, MetricsPort.Tag.of("outcome", rowOutcome));
        }
    }

    private static String outcome(PaymentBatchStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    private static DomainEvent event(PaymentBatch batch, Instant occurredAt) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("batchId", batch.id().toString());
        payload.put("tenantId", batch.tenantId().toString());
        payload.put("sourceAccountId", batch.sourceAccountId().toString());
        payload.put("fileName", batch.fileName());
        payload.put("status", batch.status().name());
        payload.put("lineCount", batch.lineCount());
        payload.put("successCount", batch.successCount());
        payload.put("failureCount", batch.failureCount());
        return new DomainEvent(
                "payment_batch",
                batch.id().toString(),
                "payment_batch.imported",
                payload,
                occurredAt);
    }

    /**
     * Stable identifier for the logical batch represented by a file. Including
     * tenant and source keeps two tenants/accounts with identical files apart.
     */
    static PaymentBatchId deterministicBatchId(
            TenantId tenantId, AccountId sourceAccountId, byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(tenantId.toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(sourceAccountId.toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(content);
            String hash = HexFormat.of().formatHex(digest.digest());
            byte[] name = ("segara-payment-batch:" + hash)
                    .getBytes(StandardCharsets.UTF_8);
            return new PaymentBatchId(UUID.nameUUIDFromBytes(name));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
