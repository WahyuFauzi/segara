package io.segara.core.port;

import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.PaymentOrder;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository {

    PaymentOrder save(PaymentOrder payment);

    Optional<PaymentOrder> findById(TenantId tenantId, PaymentId paymentId);

    Optional<PaymentOrder> findByIdempotencyKey(TenantId tenantId, String idempotencyKey);

    List<PaymentOrder> findAll(TenantId tenantId);
}
