package io.segara.domain.payments.batch;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.PaymentBatchId;
import io.segara.domain.common.PaymentBatchLineId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * One candidate payment parsed from a CSV batch file.
 *
 * <p>A valid row has a destination account and a positive amount. Rows that
 * could not be parsed are retained with a failed result so the caller receives
 * a per-row reason instead of losing the row or aborting the whole batch.
 */
public final class PaymentBatchLine {

    private static final int MAX_ERROR_LENGTH = 1000;

    private final PaymentBatchLineId id;
    private final PaymentBatchId batchId;
    private final int rowIndex;
    private final AccountId destinationAccountId;
    private final BigDecimal amount;
    private final String description;
    private final PaymentBatchLineResult result;

    private PaymentBatchLine(
            PaymentBatchLineId id,
            PaymentBatchId batchId,
            int rowIndex,
            AccountId destinationAccountId,
            BigDecimal amount,
            String description,
            PaymentBatchLineResult result) {
        this.id = Objects.requireNonNull(id, "payment batch line id");
        this.batchId = Objects.requireNonNull(batchId, "payment batch id");
        if (rowIndex < 1) {
            throw new IllegalArgumentException("payment batch line row index must be >= 1");
        }
        this.rowIndex = rowIndex;
        this.result = Objects.requireNonNull(result, "payment batch line result");

        if (result.isPending() || result.isSucceeded()) {
            if (destinationAccountId == null) {
                throw new IllegalArgumentException(
                        "payment batch line destination account id is required");
            }
            if (amount == null) {
                throw new IllegalArgumentException(
                        "payment batch line amount is required");
            }
            if (amount.signum() <= 0) {
                throw new IllegalArgumentException(
                        "payment batch line amount must be positive");
            }
        }
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.description = description == null ? null : description.trim();
    }

    public static PaymentBatchLine pending(
            PaymentBatchId batchId,
            int rowIndex,
            AccountId destinationAccountId,
            BigDecimal amount,
            String description) {
        return new PaymentBatchLine(
                PaymentBatchLineId.random(),
                batchId,
                rowIndex,
                destinationAccountId,
                amount,
                description,
                PaymentBatchLineResult.pending());
    }

    public static PaymentBatchLine failed(
            PaymentBatchId batchId,
            int rowIndex,
            AccountId destinationAccountId,
            BigDecimal amount,
            String description,
            String reason) {
        return new PaymentBatchLine(
                PaymentBatchLineId.random(),
                batchId,
                rowIndex,
                destinationAccountId,
                amount,
                description,
                PaymentBatchLineResult.failed(truncate(reason)));
    }

    private static String truncate(String reason) {
        if (reason == null) {
            return null;
        }
        String trimmed = reason.trim();
        return trimmed.length() <= MAX_ERROR_LENGTH
                ? trimmed
                : trimmed.substring(0, MAX_ERROR_LENGTH);
    }

    public static PaymentBatchLine restore(
            PaymentBatchLineId id,
            PaymentBatchId batchId,
            int rowIndex,
            AccountId destinationAccountId,
            BigDecimal amount,
            String description,
            PaymentBatchLineResult result) {
        return new PaymentBatchLine(
                id, batchId, rowIndex, destinationAccountId, amount, description, result);
    }

    public PaymentBatchLine withResult(PaymentBatchLineResult newResult) {
        return new PaymentBatchLine(
                id,
                batchId,
                rowIndex,
                destinationAccountId,
                amount,
                description,
                Objects.requireNonNull(newResult, "new result"));
    }

    public PaymentBatchLineId id() {
        return id;
    }

    public PaymentBatchId batchId() {
        return batchId;
    }

    public int rowIndex() {
        return rowIndex;
    }

    public AccountId destinationAccountId() {
        return destinationAccountId;
    }

    public BigDecimal amount() {
        return amount;
    }

    public String description() {
        return description;
    }

    public PaymentBatchLineResult result() {
        return result;
    }
}
