package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.PaymentBatchEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentBatchJpaRepository
        extends JpaRepository<PaymentBatchEntity, UUID> {

    @EntityGraph(attributePaths = "lines")
    Optional<PaymentBatchEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    @EntityGraph(attributePaths = "lines")
    List<PaymentBatchEntity> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);
}
