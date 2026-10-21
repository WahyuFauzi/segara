package io.segara.core.support;

import io.segara.core.port.PaymentBatchRepository;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.batch.PaymentBatch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryPaymentBatchRepository implements PaymentBatchRepository {

    private final Map<PaymentBatchId, PaymentBatch> batches = new LinkedHashMap<>();

    @Override
    public PaymentBatch save(PaymentBatch batch) {
        batches.put(batch.id(), batch);
        return batch;
    }

    @Override
    public Optional<PaymentBatch> findById(TenantId tenantId, PaymentBatchId batchId) {
        return Optional.ofNullable(batches.get(batchId))
                .filter(batch -> batch.tenantId().equals(tenantId));
    }

    @Override
    public List<PaymentBatch> findAll(TenantId tenantId) {
        List<PaymentBatch> result = new ArrayList<>();
        for (PaymentBatch batch : batches.values()) {
            if (batch.tenantId().equals(tenantId)) {
                result.add(batch);
            }
        }
        return List.copyOf(result);
    }

    public int size() {
        return batches.size();
    }
}
