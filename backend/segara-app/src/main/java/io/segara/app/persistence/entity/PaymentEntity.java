package io.segara.app.persistence.entity;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.money.Asset;
import io.segara.domain.money.Money;
import io.segara.domain.payments.PaymentOrder;
import io.segara.domain.payments.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "payments",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_payments_tenant_idempotency",
                columnNames = {"tenant_id", "idempotency_key"}))
public class PaymentEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "source_account_id", nullable = false)
    private UUID sourceAccountId;

    @Column(name = "destination_account_id", nullable = false)
    private UUID destinationAccountId;

    @Column(name = "amount", nullable = false, precision = 38, scale = 8)
    private BigDecimal amount;

    @Column(name = "asset_code", nullable = false, length = 16)
    private String assetCode;

    @Column(name = "asset_scale", nullable = false)
    private int assetScale;

    @Column(name = "reference")
    private String reference;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "initiated_by", nullable = false)
    private UUID initiatedBy;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "rejected_by")
    private UUID rejectedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PaymentEntity() {
    }

    public static PaymentEntity from(PaymentOrder payment) {
        PaymentEntity entity = new PaymentEntity();
        entity.id = payment.id().value();
        entity.tenantId = payment.tenantId().value();
        entity.sourceAccountId = payment.sourceAccountId().value();
        entity.destinationAccountId = payment.destinationAccountId().value();
        entity.amount = payment.amount().amount();
        entity.assetCode = payment.amount().asset().code();
        entity.assetScale = payment.amount().asset().scale();
        entity.reference = payment.reference();
        entity.idempotencyKey = payment.idempotencyKey();
        entity.initiatedBy = payment.initiatedBy().value();
        entity.approvedBy = payment.approvedBy() == null ? null : payment.approvedBy().value();
        entity.rejectedBy = payment.rejectedBy() == null ? null : payment.rejectedBy().value();
        entity.status = payment.status();
        entity.createdAt = payment.createdAt();
        entity.updatedAt = payment.updatedAt();
        return entity;
    }

    public PaymentOrder toDomain() {
        return PaymentOrder.restore(
                new PaymentId(id),
                new TenantId(tenantId),
                new AccountId(sourceAccountId),
                new AccountId(destinationAccountId),
                Money.of(amount, new Asset(assetCode, assetScale)),
                reference,
                idempotencyKey,
                new UserId(initiatedBy),
                approvedBy == null ? null : new UserId(approvedBy),
                rejectedBy == null ? null : new UserId(rejectedBy),
                status,
                createdAt,
                updatedAt);
    }

    public UUID getId() {
        return id;
    }
}
