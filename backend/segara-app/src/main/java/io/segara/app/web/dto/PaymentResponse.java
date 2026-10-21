package io.segara.app.web.dto;

import io.segara.domain.payments.PaymentOrder;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        String id,
        String tenantId,
        String status,
        String sourceAccountId,
        String destinationAccountId,
        BigDecimal amount,
        String assetCode,
        int assetScale,
        String reference,
        String idempotencyKey,
        String initiatedBy,
        String approvedBy,
        String rejectedBy,
        Instant createdAt,
        Instant updatedAt) {

    public static PaymentResponse from(PaymentOrder payment) {
        return new PaymentResponse(
                payment.id().toString(),
                payment.tenantId().toString(),
                payment.status().name(),
                payment.sourceAccountId().toString(),
                payment.destinationAccountId().toString(),
                payment.amount().amount(),
                payment.amount().asset().code(),
                payment.amount().asset().scale(),
                payment.reference(),
                payment.idempotencyKey(),
                payment.initiatedBy().toString(),
                payment.approvedBy() == null ? null : payment.approvedBy().toString(),
                payment.rejectedBy() == null ? null : payment.rejectedBy().toString(),
                payment.createdAt(),
                payment.updatedAt());
    }
}
