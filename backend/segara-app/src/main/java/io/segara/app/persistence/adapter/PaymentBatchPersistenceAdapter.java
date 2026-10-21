package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.PaymentBatchEntity;
import io.segara.app.persistence.repository.PaymentBatchJpaRepository;
import io.segara.core.port.PaymentBatchRepository;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.batch.PaymentBatch;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class PaymentBatchPersistenceAdapter implements PaymentBatchRepository {

    private final PaymentBatchJpaRepository repository;

    public PaymentBatchPersistenceAdapter(PaymentBatchJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public PaymentBatch save(PaymentBatch batch) {
        return repository.save(PaymentBatchEntity.from(batch)).toDomain();
    }

    @Override
    public Optional<PaymentBatch> findById(TenantId tenantId, PaymentBatchId batchId) {
        return repository
                .findByTenantIdAndId(tenantId.value(), batchId.value())
                .map(PaymentBatchEntity::toDomain);
    }

    @Override
    public List<PaymentBatch> findAll(TenantId tenantId) {
        return repository.findByTenantIdOrderByCreatedAtDesc(tenantId.value()).stream()
                .map(PaymentBatchEntity::toDomain)
                .toList();
    }
}
