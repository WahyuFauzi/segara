package io.segara.domain.payments;

public enum PaymentStatus {
    PENDING_APPROVAL,
    APPROVED,
    SETTLED,
    REJECTED,
    CANCELLED
}
