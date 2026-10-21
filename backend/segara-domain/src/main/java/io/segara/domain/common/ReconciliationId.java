package io.segara.domain.common;

import java.util.Objects;
import java.util.UUID;

public record ReconciliationId(UUID value) {

    public ReconciliationId {
        Objects.requireNonNull(value, "reconciliation id value");
    }

    public static ReconciliationId of(UUID value) {
        return new ReconciliationId(value);
    }

    public static ReconciliationId of(String value) {
        return new ReconciliationId(UUID.fromString(value));
    }

    public static ReconciliationId random() {
        return new ReconciliationId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
