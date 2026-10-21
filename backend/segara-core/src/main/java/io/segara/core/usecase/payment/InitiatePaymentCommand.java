package io.segara.core.usecase.payment;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;

import java.math.BigDecimal;
import java.util.Objects;

public record InitiatePaymentCommand(
        TenantId tenantId,
        AccountId sourceAccountId,
        AccountId destinationAccountId,
        BigDecimal amount,
        String reference,
        String idempotencyKey,
        UserId initiatedBy) {

    public InitiatePaymentCommand {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(sourceAccountId, "source account id");
        Objects.requireNonNull(destinationAccountId, "destination account id");
        Objects.requireNonNull(amount, "amount");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotency key must not be blank");
        }
        Objects.requireNonNull(initiatedBy, "initiated by");
    }
}
