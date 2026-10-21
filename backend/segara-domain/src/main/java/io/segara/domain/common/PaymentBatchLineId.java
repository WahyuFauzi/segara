package io.segara.domain.common;

import java.util.Objects;
import java.util.UUID;

public record PaymentBatchLineId(UUID value) {

    public PaymentBatchLineId {
        Objects.requireNonNull(value, "payment batch line id value");
    }

    public static PaymentBatchLineId of(UUID value) {
        return new PaymentBatchLineId(value);
    }

    public static PaymentBatchLineId random() {
        return new PaymentBatchLineId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
