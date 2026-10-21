package io.segara.core.usecase.payment;

import io.segara.core.port.Clock;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.PaymentRepository;
import io.segara.core.port.SettlementRail;
import io.segara.core.port.SettlementReceipt;
import io.segara.core.port.TransactionRunner;
import io.segara.core.usecase.ledger.PostJournalEntry;
import io.segara.core.usecase.ledger.PostJournalEntryCommand;
import io.segara.core.usecase.ledger.PostingLine;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.payments.PaymentOrder;
import io.segara.domain.payments.PaymentStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Settles an approved payment through the rail, posts the corresponding
 * balanced journal entry, and marks the payment SETTLED. All writes happen in
 * one transaction.
 */
public class SettlePayment {

    private final PaymentRepository payments;
    private final SettlementRail settlementRail;
    private final PostJournalEntry postJournalEntry;
    private final OutboxPort outbox;
    private final Clock clock;
    private final TransactionRunner transactions;
    private final MetricsPort metrics;

    public SettlePayment(
            PaymentRepository payments,
            SettlementRail settlementRail,
            PostJournalEntry postJournalEntry,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        this.payments = Objects.requireNonNull(payments, "payment repository");
        this.settlementRail = Objects.requireNonNull(settlementRail, "settlement rail");
        this.postJournalEntry = Objects.requireNonNull(postJournalEntry, "post journal entry");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public PaymentOrder execute(TenantId tenantId, PaymentId paymentId) {
        return transactions.execute(() -> {
            PaymentOrder payment = payments.findById(tenantId, paymentId)
                    .orElseThrow(() -> NotFoundException.of("payment", paymentId));

            if (payment.status() != PaymentStatus.APPROVED) {
                throw new IllegalStateTransitionException(
                        "cannot settle payment " + paymentId + " in status " + payment.status());
            }

            SettlementReceipt receipt = settlementRail.settle(payment);

            postJournalEntry.execute(new PostJournalEntryCommand(
                    tenantId,
                    "Settlement of payment " + paymentId,
                    receipt.reference(),
                    List.of(
                            new PostingLine(
                                    payment.sourceAccountId(),
                                    payment.amount().amount().negate()),
                            new PostingLine(
                                    payment.destinationAccountId(),
                                    payment.amount().amount()))));

            Instant now = clock.now();
            payment.settle(now);
            payments.save(payment);
            outbox.append(PaymentEvents.of(
                    payment,
                    "payment.settled",
                    now,
                    Map.of("settlementReference", receipt.reference())));

            MetricsPort.Tag tenant = MetricsPort.Tag.of("tenant", tenantId.toString());
            MetricsPort.Tag asset = MetricsPort.Tag.of("asset", payment.amount().asset().code());
            metrics.counter(
                    "segara.payments", tenant, asset, MetricsPort.Tag.of("action", "settled"));
            metrics.counter("segara.payments.settled", tenant, asset);
            return payment;
        });
    }
}
