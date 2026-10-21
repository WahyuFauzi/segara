package io.segara.core.usecase.payment;

import io.segara.core.port.PaymentRepository;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.payments.PaymentOrder;

import java.util.Objects;

public class GetPayment {

    private final PaymentRepository payments;

    public GetPayment(PaymentRepository payments) {
        this.payments = Objects.requireNonNull(payments, "payment repository");
    }

    public PaymentOrder execute(TenantId tenantId, PaymentId paymentId) {
        return payments.findById(tenantId, paymentId)
                .orElseThrow(() -> NotFoundException.of("payment", paymentId));
    }
}
