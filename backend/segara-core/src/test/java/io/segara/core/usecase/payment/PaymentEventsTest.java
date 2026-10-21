package io.segara.core.usecase.payment;

import io.segara.core.port.DomainEvent;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.payments.PaymentOrder;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentEventsTest {

    private static final TenantId TENANT =
            TenantId.of("00000000-0000-0000-0000-000000000001");
    private static final AccountId SOURCE = AccountId.random();
    private static final AccountId DESTINATION = AccountId.random();
    private static final UserId MAKER = UserId.random();
    private static final UserId CHECKER = UserId.random();
    private static final Instant NOW = Instant.parse("2026-10-19T00:00:00Z");

    private static PaymentOrder payment(String reference) {
        return PaymentOrder.initiate(
                TENANT,
                SOURCE,
                DESTINATION,
                Money.of("100.00", Asset.USD),
                reference,
                "idem-1",
                MAKER,
                NOW);
    }

    @Test
    void buildsAPaymentInitiatedEvent() {
        PaymentOrder order = payment("Invoice 42");

        DomainEvent event = PaymentEvents.of(order, "payment.initiated", NOW, Map.of());

        assertEquals("payment", event.aggregateType());
        assertEquals(order.id().toString(), event.aggregateId());
        assertEquals("payment.initiated", event.eventType());
        assertEquals(NOW, event.occurredAt());
        assertEquals(order.id().toString(), event.payload().get("paymentId"));
        assertEquals(TENANT.toString(), event.payload().get("tenantId"));
        assertEquals(SOURCE.toString(), event.payload().get("sourceAccountId"));
        assertEquals(DESTINATION.toString(), event.payload().get("destinationAccountId"));
        assertEquals("100.00", event.payload().get("amount"));
        assertEquals("USD", event.payload().get("assetCode"));
        assertEquals(2, event.payload().get("assetScale"));
        assertEquals("PENDING_APPROVAL", event.payload().get("status"));
        assertEquals("Invoice 42", event.payload().get("reference"));
    }

    @Test
    void mapsTheCurrentStatusOntoEveryLifecycleEvent() {
        PaymentOrder order = payment("Invoice 42");

        order.approve(CHECKER, NOW);
        assertEquals("APPROVED", PaymentEvents.of(
                order, "payment.approved", NOW, Map.of()).payload().get("status"));

        order.settle(NOW);
        assertEquals("SETTLED", PaymentEvents.of(
                order, "payment.settled", NOW, Map.of()).payload().get("status"));

        PaymentOrder rejected = payment("Invoice 43");
        rejected.reject(CHECKER, NOW);
        assertEquals("REJECTED", PaymentEvents.of(
                rejected, "payment.rejected", NOW, Map.of()).payload().get("status"));

        PaymentOrder cancelled = payment("Invoice 44");
        cancelled.cancel(MAKER, NOW);
        assertEquals("CANCELLED", PaymentEvents.of(
                cancelled, "payment.cancelled", NOW, Map.of()).payload().get("status"));
    }

    @Test
    void replacesAMissingReferenceWithAnEmptyString() {
        DomainEvent event = PaymentEvents.of(
                payment(null), "payment.initiated", NOW, Map.of());

        assertEquals("", event.payload().get("reference"));
        assertFalse(event.payload().containsKey("settlementReference"));
    }

    @Test
    void mergesExtraPayloadEntries() {
        DomainEvent event = PaymentEvents.of(
                payment("Invoice 42"),
                "payment.settled",
                NOW,
                Map.of("settlementReference", "SIM-1"));

        assertEquals("SIM-1", event.payload().get("settlementReference"));
        assertTrue(event.payload().containsKey("status"));
    }

    @Test
    void keepsThePaymentIdStableAcrossEvents() {
        PaymentOrder order = payment("Invoice 42");

        DomainEvent initiated = PaymentEvents.of(order, "payment.initiated", NOW, Map.of());
        order.approve(CHECKER, NOW);
        DomainEvent approved = PaymentEvents.of(order, "payment.approved", NOW, Map.of());

        assertEquals(initiated.aggregateId(), approved.aggregateId());
        assertEquals(order.id(), PaymentId.of(initiated.aggregateId()));
    }
}
