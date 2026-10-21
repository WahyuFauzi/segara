package io.segara.core.usecase.payment;

import io.segara.core.port.PaymentRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.PaymentOrder;

import java.util.List;
import java.util.Objects;

public class ListPayments {

    private final PaymentRepository payments;

    public ListPayments(PaymentRepository payments) {
        this.payments = Objects.requireNonNull(payments, "payment repository");
    }

    public List<PaymentOrder> execute(TenantId tenantId) {
        return payments.findAll(tenantId);
    }
}
