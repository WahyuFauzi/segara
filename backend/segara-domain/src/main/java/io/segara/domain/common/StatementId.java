package io.segara.domain.common;

import java.util.Objects;
import java.util.UUID;

public record StatementId(UUID value) {

    public StatementId {
        Objects.requireNonNull(value, "statement id value");
    }

    public static StatementId of(UUID value) {
        return new StatementId(value);
    }

    public static StatementId of(String value) {
        return new StatementId(UUID.fromString(value));
    }

    public static StatementId random() {
        return new StatementId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
