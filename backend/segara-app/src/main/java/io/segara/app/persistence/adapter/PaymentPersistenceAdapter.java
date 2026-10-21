package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.PaymentEntity;
import io.segara.app.persistence.repository.PaymentJpaRepository;
import io.segara.core.port.PaymentRepository;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.PaymentOrder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class PaymentPersistenceAdapter implements PaymentRepository {

    private final PaymentJpaRepository repository;

    public PaymentPersistenceAdapter(PaymentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public PaymentOrder save(PaymentOrder payment) {
        return repository.save(PaymentEntity.from(payment)).toDomain();
    }

    @Override
    public Optional<PaymentOrder> findById(TenantId tenantId, PaymentId paymentId) {
        return repository
                .findByTenantIdAndId(tenantId.value(), paymentId.value())
                .map(PaymentEntity::toDomain);
    }

    @Override
    public Optional<PaymentOrder> findByIdempotencyKey(
            TenantId tenantId, String idempotencyKey) {
        return repository
                .findByTenantIdAndIdempotencyKey(tenantId.value(), idempotencyKey)
                .map(PaymentEntity::toDomain);
    }

    @Override
    public List<PaymentOrder> findAll(TenantId tenantId) {
        return repository.findByTenantIdOrderByCreatedAtDesc(tenantId.value()).stream()
                .map(PaymentEntity::toDomain)
                .toList();
    }
}
