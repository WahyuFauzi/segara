package io.segara.core.usecase.payment.batch;

import io.segara.core.port.PaymentBatchRepository;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.payments.batch.PaymentBatch;

import java.util.Objects;

public class GetPaymentBatch {

    private final PaymentBatchRepository batches;

    public GetPaymentBatch(PaymentBatchRepository batches) {
        this.batches = Objects.requireNonNull(batches, "payment batch repository");
    }

    public PaymentBatch execute(TenantId tenantId, PaymentBatchId batchId) {
        return batches.findById(tenantId, batchId)
                .orElseThrow(() -> NotFoundException.of("payment batch", batchId));
    }
}
