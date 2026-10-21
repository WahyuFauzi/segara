package io.segara.app.persistence.entity;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.payments.batch.PaymentBatch;
import io.segara.domain.payments.batch.PaymentBatchLine;
import io.segara.domain.payments.batch.PaymentBatchStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "payment_batches")
public class PaymentBatchEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "source_account_id", nullable = false)
    private UUID sourceAccountId;

    @Column(name = "uploaded_by", nullable = false)
    private UUID uploadedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentBatchStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(
            mappedBy = "batch",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.EAGER)
    @OrderBy("rowIndex ASC")
    private List<PaymentBatchLineEntity> lines = new ArrayList<>();

    protected PaymentBatchEntity() {
    }

    public static PaymentBatchEntity from(PaymentBatch batch) {
        PaymentBatchEntity entity = new PaymentBatchEntity();
        entity.id = batch.id().value();
        entity.tenantId = batch.tenantId().value();
        entity.fileName = batch.fileName();
        entity.sourceAccountId = batch.sourceAccountId().value();
        entity.uploadedBy = batch.uploadedBy().value();
        entity.status = batch.status();
        entity.createdAt = batch.createdAt();
        entity.updatedAt = batch.updatedAt();
        for (PaymentBatchLine line : batch.lines()) {
            entity.lines.add(PaymentBatchLineEntity.from(entity, batch.tenantId(), line));
        }
        return entity;
    }

    public PaymentBatch toDomain() {
        List<PaymentBatchLine> mapped = lines.stream()
                .map(PaymentBatchLineEntity::toDomain)
                .toList();
        return PaymentBatch.restore(
                new PaymentBatchId(id),
                new TenantId(tenantId),
                fileName,
                new AccountId(sourceAccountId),
                new UserId(uploadedBy),
                status,
                createdAt,
                updatedAt,
                mapped);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }
}
