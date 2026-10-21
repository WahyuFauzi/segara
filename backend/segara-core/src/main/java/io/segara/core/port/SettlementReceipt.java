package io.segara.core.port;

import java.util.Objects;

public record SettlementReceipt(String reference) {

    public SettlementReceipt {
        Objects.requireNonNull(reference, "settlement reference");
    }
}
