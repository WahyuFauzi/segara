package io.segara.core.usecase.payment.batch;

import io.segara.core.port.PaymentBatchRepository;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.batch.PaymentBatch;

import java.util.List;
import java.util.Objects;

public class ListPaymentBatches {

    private final PaymentBatchRepository batches;

    public ListPaymentBatches(PaymentBatchRepository batches) {
        this.batches = Objects.requireNonNull(batches, "payment batch repository");
    }

    public List<PaymentBatch> execute(TenantId tenantId) {
        return batches.findAll(tenantId);
    }
}
