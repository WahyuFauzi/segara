package io.segara.app.persistence.entity;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.PaymentBatchLineId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.payments.batch.PaymentBatchLine;
import io.segara.domain.payments.batch.PaymentBatchLineResult;
import io.segara.domain.payments.batch.PaymentBatchLineStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
        name = "payment_batch_lines",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_payment_batch_lines_batch_row",
                columnNames = {"batch_id", "row_index"}))
public class PaymentBatchLineEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private PaymentBatchEntity batch;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "row_index", nullable = false)
    private int rowIndex;

    @Column(name = "destination_account_id")
    private UUID destinationAccountId;

    @Column(name = "amount", precision = 38, scale = 8)
    private BigDecimal amount;

    @Column(name = "description", length = 1024)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentBatchLineStatus status;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "error", length = 1000)
    private String error;

    protected PaymentBatchLineEntity() {
    }

    public static PaymentBatchLineEntity from(
            PaymentBatchEntity batch, TenantId tenantId, PaymentBatchLine line) {
        PaymentBatchLineEntity entity = new PaymentBatchLineEntity();
        entity.id = line.id().value();
        entity.batch = batch;
        entity.tenantId = tenantId.value();
        entity.rowIndex = line.rowIndex();
        entity.destinationAccountId = line.destinationAccountId() == null
                ? null
                : line.destinationAccountId().value();
        entity.amount = line.amount();
        entity.description = line.description();
        entity.status = line.result().status();
        entity.paymentId = line.result().paymentId() == null
                ? null
                : line.result().paymentId().value();
        entity.error = line.result().error();
        return entity;
    }

    public PaymentBatchLine toDomain() {
        PaymentBatchLineResult result = switch (status) {
            case PENDING -> PaymentBatchLineResult.pending();
            case SUCCEEDED -> PaymentBatchLineResult.succeeded(new PaymentId(paymentId));
            case FAILED -> PaymentBatchLineResult.failed(error);
        };
        return PaymentBatchLine.restore(
                new PaymentBatchLineId(id),
                new PaymentBatchId(batch.getId()),
                rowIndex,
                destinationAccountId == null ? null : new AccountId(destinationAccountId),
                amount,
                description,
                result);
    }
}
