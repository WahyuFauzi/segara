package io.segara.domain.payments.batch;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.TenantId;
import io.segara.domain.common.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A batch of outgoing payments imported from a CSV file.
 *
 * <p>The batch and its lines are an audit record; each line independently calls
 * the normal payment initiation flow. The aggregate therefore never moves
 * money itself — it records which payments were created (or why they failed).
 */
public final class PaymentBatch {

    private final PaymentBatchId id;
    private final TenantId tenantId;
    private final String fileName;
    private final AccountId sourceAccountId;
    private final UserId uploadedBy;
    private final Instant createdAt;

    private List<PaymentBatchLine> lines;
    private PaymentBatchStatus status;
    private Instant updatedAt;

    private PaymentBatch(
            PaymentBatchId id,
            TenantId tenantId,
            String fileName,
            AccountId sourceAccountId,
            UserId uploadedBy,
            List<PaymentBatchLine> lines,
            PaymentBatchStatus status,
            Instant createdAt,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "payment batch id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.fileName = requireFileName(fileName);
        this.sourceAccountId = Objects.requireNonNull(sourceAccountId, "source account id");
        this.uploadedBy = Objects.requireNonNull(uploadedBy, "uploaded by");
        this.status = Objects.requireNonNull(status, "payment batch status");
        this.createdAt = Objects.requireNonNull(createdAt, "created at");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updated at");
        this.lines = validateLines(id, lines);
    }

    public static PaymentBatch created(
            PaymentBatchId id,
            TenantId tenantId,
            String fileName,
            AccountId sourceAccountId,
            UserId uploadedBy,
            List<PaymentBatchLine> lines,
            Instant at) {
        return new PaymentBatch(
                id,
                tenantId,
                fileName,
                sourceAccountId,
                uploadedBy,
                lines,
                PaymentBatchStatus.PARSED,
                at,
                at);
    }

    public static PaymentBatch restore(
            PaymentBatchId id,
            TenantId tenantId,
            String fileName,
            AccountId sourceAccountId,
            UserId uploadedBy,
            PaymentBatchStatus status,
            Instant createdAt,
            Instant updatedAt,
            List<PaymentBatchLine> lines) {
        return new PaymentBatch(
                id,
                tenantId,
                fileName,
                sourceAccountId,
                uploadedBy,
                lines,
                status,
                createdAt,
                updatedAt);
    }

    private static String requireFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("payment batch file name must not be blank");
        }
        String trimmed = fileName.trim();
        if (trimmed.length() > 255) {
            throw new IllegalArgumentException("payment batch file name is too long");
        }
        return trimmed;
    }

    private static List<PaymentBatchLine> validateLines(
            PaymentBatchId batchId, List<PaymentBatchLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("a payment batch needs at least one line");
        }
        List<PaymentBatchLine> copy = List.copyOf(lines);
        Set<Integer> seen = new HashSet<>();
        for (PaymentBatchLine line : copy) {
            Objects.requireNonNull(line, "payment batch line");
            if (!line.batchId().equals(batchId)) {
                throw new IllegalArgumentException(
                        "payment batch line belongs to a different batch");
            }
            if (!seen.add(line.rowIndex())) {
                throw new IllegalArgumentException(
                        "duplicate payment batch row index: " + line.rowIndex());
            }
        }
        return new ArrayList<>(copy);
    }

    /**
     * Records the outcome of one row. Row results are only accepted while the
     * batch is still being processed and the line has not been resolved yet.
     */
    public void recordResult(int rowIndex, PaymentBatchLineResult result, Instant at) {
        if (status != PaymentBatchStatus.PARSED) {
            throw new IllegalStateException(
                    "cannot record results for a batch in status " + status);
        }
        Objects.requireNonNull(result, "line result");
        if (result.isPending()) {
            throw new IllegalArgumentException("cannot record a pending result");
        }
        int index = indexOf(rowIndex);
        PaymentBatchLine line = lines.get(index);
        if (!line.result().isPending()) {
            throw new IllegalStateException(
                    "line " + rowIndex + " has already been processed");
        }
        lines.set(index, line.withResult(result));
        this.updatedAt = Objects.requireNonNull(at, "result at");
    }

    /**
     * Derives the final batch status from the per-line results. Every line must
     * be resolved first.
     */
    public void complete(Instant at) {
        if (status != PaymentBatchStatus.PARSED) {
            return;
        }
        if (lines.stream().anyMatch(line -> line.result().isPending())) {
            throw new IllegalStateException(
                    "cannot complete a batch while lines are still pending");
        }
        long succeeded = successCount();
        long failed = failureCount();
        if (succeeded == 0) {
            this.status = PaymentBatchStatus.FAILED;
        } else if (failed == 0) {
            this.status = PaymentBatchStatus.PROCESSED;
        } else {
            this.status = PaymentBatchStatus.PARTIAL_FAILURE;
        }
        this.updatedAt = Objects.requireNonNull(at, "completed at");
    }

    private int indexOf(int rowIndex) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).rowIndex() == rowIndex) {
                return i;
            }
        }
        throw new IllegalArgumentException("unknown payment batch row index: " + rowIndex);
    }

    public Optional<PaymentBatchLine> line(int rowIndex) {
        for (PaymentBatchLine line : lines) {
            if (line.rowIndex() == rowIndex) {
                return Optional.of(line);
            }
        }
        return Optional.empty();
    }

    public PaymentBatchId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public String fileName() {
        return fileName;
    }

    public AccountId sourceAccountId() {
        return sourceAccountId;
    }

    public UserId uploadedBy() {
        return uploadedBy;
    }

    public PaymentBatchStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public List<PaymentBatchLine> lines() {
        return List.copyOf(lines);
    }

    public int lineCount() {
        return lines.size();
    }

    public long successCount() {
        return lines.stream().filter(line -> line.result().isSucceeded()).count();
    }

    public long failureCount() {
        return lines.stream().filter(line -> line.result().isFailed()).count();
    }
}
