package io.segara.domain.common;

import java.util.Objects;
import java.util.UUID;

public record PaymentBatchId(UUID value) {

    public PaymentBatchId {
        Objects.requireNonNull(value, "payment batch id value");
    }

    public static PaymentBatchId of(UUID value) {
        return new PaymentBatchId(value);
    }

    public static PaymentBatchId of(String value) {
        return new PaymentBatchId(UUID.fromString(value));
    }

    public static PaymentBatchId random() {
        return new PaymentBatchId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
