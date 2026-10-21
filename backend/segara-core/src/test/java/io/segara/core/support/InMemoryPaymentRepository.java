package io.segara.core.support;

import io.segara.core.port.PaymentRepository;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.PaymentOrder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<PaymentId, PaymentOrder> payments = new LinkedHashMap<>();

    @Override
    public PaymentOrder save(PaymentOrder payment) {
        payments.put(payment.id(), payment);
        return payment;
    }

    @Override
    public Optional<PaymentOrder> findById(TenantId tenantId, PaymentId paymentId) {
        return Optional.ofNullable(payments.get(paymentId))
                .filter(payment -> payment.tenantId().equals(tenantId));
    }

    @Override
    public Optional<PaymentOrder> findByIdempotencyKey(TenantId tenantId, String idempotencyKey) {
        return payments.values().stream()
                .filter(payment -> payment.tenantId().equals(tenantId))
                .filter(payment -> payment.idempotencyKey().equals(idempotencyKey))
                .findFirst();
    }

    @Override
    public List<PaymentOrder> findAll(TenantId tenantId) {
        return new ArrayList<>(payments.values().stream()
                .filter(payment -> payment.tenantId().equals(tenantId))
                .toList());
    }

    public int size() {
        return payments.size();
    }
}
