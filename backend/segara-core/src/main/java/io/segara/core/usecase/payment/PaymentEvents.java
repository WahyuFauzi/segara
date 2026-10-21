package io.segara.core.usecase.payment;

import io.segara.core.port.DomainEvent;
import io.segara.domain.payments.PaymentOrder;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

final class PaymentEvents {

    private PaymentEvents() {
    }

    static DomainEvent of(
            PaymentOrder payment,
            String eventType,
            Instant occurredAt,
            Map<String, Object> extra) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("paymentId", payment.id().toString());
        payload.put("tenantId", payment.tenantId().toString());
        payload.put("sourceAccountId", payment.sourceAccountId().toString());
        payload.put("destinationAccountId", payment.destinationAccountId().toString());
        payload.put("amount", payment.amount().amount().toPlainString());
        payload.put("assetCode", payment.amount().asset().code());
        payload.put("assetScale", payment.amount().asset().scale());
        payload.put("status", payment.status().name());
        payload.put("reference", payment.reference() == null ? "" : payment.reference());
        payload.putAll(extra);
        return new DomainEvent(
                "payment", payment.id().toString(), eventType, payload, occurredAt);
    }
}
