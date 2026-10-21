package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentJpaRepository extends JpaRepository<PaymentEntity, UUID> {

    Optional<PaymentEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    Optional<PaymentEntity> findByTenantIdAndIdempotencyKey(
            UUID tenantId, String idempotencyKey);

    List<PaymentEntity> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);
}
