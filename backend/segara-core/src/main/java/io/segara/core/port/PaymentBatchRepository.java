package io.segara.core.port;

import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.batch.PaymentBatch;

import java.util.List;
import java.util.Optional;

public interface PaymentBatchRepository {

    PaymentBatch save(PaymentBatch batch);

    Optional<PaymentBatch> findById(TenantId tenantId, PaymentBatchId batchId);

    List<PaymentBatch> findAll(TenantId tenantId);
}
