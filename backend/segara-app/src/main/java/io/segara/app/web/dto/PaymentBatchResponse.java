package io.segara.app.web.dto;

import io.segara.domain.payments.batch.PaymentBatch;
import io.segara.domain.payments.batch.PaymentBatchLine;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PaymentBatchResponse(
        String id,
        String tenantId,
        String fileName,
        String sourceAccountId,
        String uploadedBy,
        String status,
        Instant createdAt,
        Instant updatedAt,
        int lineCount,
        long successCount,
        long failureCount,
        List<PaymentBatchLineResponse> lines) {

    public static PaymentBatchResponse from(PaymentBatch batch) {
        return new PaymentBatchResponse(
                batch.id().toString(),
                batch.tenantId().toString(),
                batch.fileName(),
                batch.sourceAccountId().toString(),
                batch.uploadedBy().toString(),
                batch.status().name(),
                batch.createdAt(),
                batch.updatedAt(),
                batch.lineCount(),
                batch.successCount(),
                batch.failureCount(),
                batch.lines().stream().map(PaymentBatchLineResponse::from).toList());
    }

    public record PaymentBatchLineResponse(
            int rowIndex,
            String destinationAccountId,
            BigDecimal amount,
            String description,
            String status,
            String paymentId,
            String error) {

        public static PaymentBatchLineResponse from(PaymentBatchLine line) {
            return new PaymentBatchLineResponse(
                    line.rowIndex(),
                    line.destinationAccountId() == null
                            ? null
                            : line.destinationAccountId().toString(),
                    line.amount(),
                    line.description(),
                    line.result().status().name(),
                    line.result().paymentId() == null
                            ? null
                            : line.result().paymentId().toString(),
                    line.result().error());
        }
    }
}
