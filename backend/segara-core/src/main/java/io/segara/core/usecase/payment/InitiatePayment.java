package io.segara.core.usecase.payment;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.Clock;
import io.segara.core.port.IdempotencyStore;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.PaymentRepository;
import io.segara.core.port.StoredIdempotency;
import io.segara.core.port.TransactionRunner;
import io.segara.domain.common.PaymentId;
import io.segara.domain.exceptions.ConcurrentIdempotencyException;
import io.segara.domain.exceptions.DuplicateIdempotencyKeyException;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.Account;
import io.segara.domain.money.Money;
import io.segara.domain.payments.PaymentOrder;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class InitiatePayment {

    private final AccountRepository accounts;
    private final PaymentRepository payments;
    private final IdempotencyStore idempotencyStore;
    private final OutboxPort outbox;
    private final Clock clock;
    private final TransactionRunner transactions;
    private final MetricsPort metrics;

    public InitiatePayment(
            AccountRepository accounts,
            PaymentRepository payments,
            IdempotencyStore idempotencyStore,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.payments = Objects.requireNonNull(payments, "payment repository");
        this.idempotencyStore = Objects.requireNonNull(idempotencyStore, "idempotency store");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public PaymentOrder execute(InitiatePaymentCommand command) {
        Objects.requireNonNull(command, "command");
        String requestHash = RequestFingerprint.of(
                command.tenantId(),
                command.idempotencyKey(),
                command.sourceAccountId(),
                command.destinationAccountId(),
                command.amount(),
                command.reference(),
                command.initiatedBy());

        MetricsPort.Tag tenant = MetricsPort.Tag.of("tenant", command.tenantId().toString());
        try {
            return metrics.time(
                    "segara.payments.initiate.duration",
                    () -> transactions.execute(() -> initiate(command, requestHash, tenant)),
                    tenant);
        } catch (ConcurrentIdempotencyException conflict) {
            // Another request won the race: the unique key is now committed,
            // so a replay returns the single winning payment.
            return metrics.time(
                    "segara.payments.initiate.duration",
                    () -> transactions.execute(() -> findReplay(command, requestHash)
                            .orElseThrow(() -> new ConcurrentIdempotencyException(
                                    "idempotency key committed but payment is not visible yet"))),
                    tenant);
        }
    }

    private PaymentOrder initiate(
            InitiatePaymentCommand command, String requestHash, MetricsPort.Tag tenant) {
        Optional<PaymentOrder> replay = findReplay(command, requestHash);
        if (replay.isPresent()) {
            return replay.get();
        }

        Account source = accounts.findById(command.tenantId(), command.sourceAccountId())
                .orElseThrow(() -> NotFoundException.of(
                        "source account", command.sourceAccountId()));
        Account destination = accounts.findById(
                        command.tenantId(), command.destinationAccountId())
                .orElseThrow(() -> NotFoundException.of(
                        "destination account", command.destinationAccountId()));

        if (!source.asset().equals(destination.asset())) {
            throw new IllegalArgumentException(
                    "source and destination accounts must use the same asset");
        }

        Instant now = clock.now();
        PaymentOrder payment = PaymentOrder.initiate(
                command.tenantId(),
                source.id(),
                destination.id(),
                Money.of(command.amount(), source.asset()),
                command.reference(),
                command.idempotencyKey(),
                command.initiatedBy(),
                now);

        payments.save(payment);
        idempotencyStore.save(new StoredIdempotency(
                command.tenantId(),
                command.idempotencyKey(),
                requestHash,
                "payment",
                payment.id().toString(),
                now));
        outbox.append(PaymentEvents.of(payment, "payment.initiated", now, Map.of()));

        metrics.counter(
                "segara.payments",
                tenant,
                MetricsPort.Tag.of("asset", payment.amount().asset().code()),
                MetricsPort.Tag.of("action", "initiated"));
        return payment;
    }

    private Optional<PaymentOrder> findReplay(
            InitiatePaymentCommand command, String requestHash) {
        Optional<StoredIdempotency> stored =
                idempotencyStore.find(command.tenantId(), command.idempotencyKey());
        if (stored.isEmpty()) {
            return Optional.empty();
        }

        StoredIdempotency previous = stored.get();
        if (!previous.requestHash().equals(requestHash)) {
            throw new DuplicateIdempotencyKeyException(
                    "idempotency key was already used with a different request payload");
        }

        PaymentId paymentId = PaymentId.of(previous.resourceId());
        return Optional.of(payments.findById(command.tenantId(), paymentId)
                .orElseThrow(() -> NotFoundException.of("payment", paymentId)));
    }
}
