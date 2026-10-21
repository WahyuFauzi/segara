package io.segara.domain.payments;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;
import io.segara.domain.exceptions.IllegalStateTransitionException;
import io.segara.domain.money.Money;

import java.time.Instant;
import java.util.Objects;

/**
 * A payment order moving funds between two tenant accounts.
 *
 * <p>State machine:
 * <pre>
 * PENDING_APPROVAL --approve--> APPROVED --settle--> SETTLED
 *        |                          |
 *        +--reject--> REJECTED      +--cancel--> CANCELLED
 *        +--cancel--> CANCELLED
 * </pre>
 * Approval follows maker-checker: the initiator cannot approve their own payment.
 */
public final class PaymentOrder {

    private final PaymentId id;
    private final TenantId tenantId;
    private final AccountId sourceAccountId;
    private final AccountId destinationAccountId;
    private final Money amount;
    private final String reference;
    private final String idempotencyKey;
    private final UserId initiatedBy;
    private final Instant createdAt;

    private UserId approvedBy;
    private UserId rejectedBy;
    private PaymentStatus status;
    private Instant updatedAt;

    private PaymentOrder(
            PaymentId id,
            TenantId tenantId,
            AccountId sourceAccountId,
            AccountId destinationAccountId,
            Money amount,
            String reference,
            String idempotencyKey,
            UserId initiatedBy,
            UserId approvedBy,
            UserId rejectedBy,
            PaymentStatus status,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "payment id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.sourceAccountId = Objects.requireNonNull(sourceAccountId, "source account id");
        this.destinationAccountId =
                Objects.requireNonNull(destinationAccountId, "destination account id");
        this.amount = Objects.requireNonNull(amount, "amount");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("payment amount must be positive");
        }
        if (sourceAccountId.equals(destinationAccountId)) {
            throw new IllegalArgumentException("source and destination accounts must differ");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotency key must not be blank");
        }
        this.reference = reference;
        this.idempotencyKey = idempotencyKey;
        this.initiatedBy = Objects.requireNonNull(initiatedBy, "initiated by");
        this.approvedBy = approvedBy;
        this.rejectedBy = rejectedBy;
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "created at");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updated at");
    }

    public static PaymentOrder initiate(
            TenantId tenantId,
            AccountId sourceAccountId,
            AccountId destinationAccountId,
            Money amount,
            String reference,
            String idempotencyKey,
            UserId initiatedBy,
            Instant createdAt) {
        return new PaymentOrder(
                PaymentId.random(),
                tenantId,
                sourceAccountId,
                destinationAccountId,
                amount,
                reference,
                idempotencyKey,
                initiatedBy,
                null,
                null,
                PaymentStatus.PENDING_APPROVAL,
                createdAt,
                createdAt);
    }

    public static PaymentOrder restore(
            PaymentId id,
            TenantId tenantId,
            AccountId sourceAccountId,
            AccountId destinationAccountId,
            Money amount,
            String reference,
            String idempotencyKey,
            UserId initiatedBy,
            UserId approvedBy,
            UserId rejectedBy,
            PaymentStatus status,
            Instant createdAt,
            Instant updatedAt) {
        return new PaymentOrder(
                id,
                tenantId,
                sourceAccountId,
                destinationAccountId,
                amount,
                reference,
                idempotencyKey,
                initiatedBy,
                approvedBy,
                rejectedBy,
                status,
                createdAt,
                updatedAt);
    }

    public void approve(UserId approver, Instant at) {
        requireStatus(PaymentStatus.PENDING_APPROVAL, "approve");
        Objects.requireNonNull(approver, "approver");
        if (approver.equals(initiatedBy)) {
            throw new IllegalStateTransitionException(
                    "maker-checker violation: the initiator cannot approve their own payment");
        }
        this.approvedBy = approver;
        this.status = PaymentStatus.APPROVED;
        this.updatedAt = Objects.requireNonNull(at, "approved at");
    }

    public void reject(UserId rejecter, Instant at) {
        requireStatus(PaymentStatus.PENDING_APPROVAL, "reject");
        this.rejectedBy = Objects.requireNonNull(rejecter, "rejecter");
        this.status = PaymentStatus.REJECTED;
        this.updatedAt = Objects.requireNonNull(at, "rejected at");
    }

    public void cancel(UserId actor, Instant at) {
        requireStatus(PaymentStatus.PENDING_APPROVAL, "cancel");
        Objects.requireNonNull(actor, "actor");
        this.status = PaymentStatus.CANCELLED;
        this.updatedAt = Objects.requireNonNull(at, "cancelled at");
    }

    public void settle(Instant at) {
        requireStatus(PaymentStatus.APPROVED, "settle");
        this.status = PaymentStatus.SETTLED;
        this.updatedAt = Objects.requireNonNull(at, "settled at");
    }

    private void requireStatus(PaymentStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateTransitionException(
                    "cannot " + action + " payment " + id + " in status " + status);
        }
    }

    public PaymentId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public AccountId sourceAccountId() {
        return sourceAccountId;
    }

    public AccountId destinationAccountId() {
        return destinationAccountId;
    }

    public Money amount() {
        return amount;
    }

    public String reference() {
        return reference;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public UserId initiatedBy() {
        return initiatedBy;
    }

    public UserId approvedBy() {
        return approvedBy;
    }

    public UserId rejectedBy() {
        return rejectedBy;
    }

    public PaymentStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
