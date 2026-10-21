package io.segara.core.usecase.payment;

import io.segara.core.port.Clock;
import io.segara.core.port.MetricsPort;
import io.segara.core.port.OutboxPort;
import io.segara.core.port.PaymentRepository;
import io.segara.core.port.TransactionRunner;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.payments.PaymentOrder;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public class RejectPayment {

    private final PaymentRepository payments;
    private final OutboxPort outbox;
    private final Clock clock;
    private final TransactionRunner transactions;
    private final MetricsPort metrics;

    public RejectPayment(
            PaymentRepository payments,
            OutboxPort outbox,
            Clock clock,
            TransactionRunner transactions,
            MetricsPort metrics) {
        this.payments = Objects.requireNonNull(payments, "payment repository");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.transactions = Objects.requireNonNull(transactions, "transaction runner");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public PaymentOrder execute(TenantId tenantId, PaymentId paymentId, UserId rejecter) {
        return transactions.execute(() -> {
            PaymentOrder payment = payments.findById(tenantId, paymentId)
                    .orElseThrow(() -> NotFoundException.of("payment", paymentId));

            Instant now = clock.now();
            payment.reject(rejecter, now);
            payments.save(payment);
            outbox.append(PaymentEvents.of(payment, "payment.rejected", now, Map.of()));
            metrics.counter(
                    "segara.payments",
                    MetricsPort.Tag.of("tenant", tenantId.toString()),
                    MetricsPort.Tag.of("asset", payment.amount().asset().code()),
                    MetricsPort.Tag.of("action", "rejected"));
            return payment;
        });
    }
}
