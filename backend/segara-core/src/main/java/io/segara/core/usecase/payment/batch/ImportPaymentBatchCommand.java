package io.segara.core.usecase.payment.batch;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;

import java.util.Objects;

public record ImportPaymentBatchCommand(
        TenantId tenantId,
        AccountId sourceAccountId,
        String fileName,
        UserId uploadedBy,
        byte[] content) {

    public ImportPaymentBatchCommand {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(sourceAccountId, "source account id");
        Objects.requireNonNull(uploadedBy, "uploaded by");
        Objects.requireNonNull(content, "payment batch content");
        if (content.length == 0) {
            throw new IllegalArgumentException("payment batch content must not be empty");
        }
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("payment batch file name must not be blank");
        }
        fileName = fileName.trim();
    }
}
