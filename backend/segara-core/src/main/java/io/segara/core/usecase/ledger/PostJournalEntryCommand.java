package io.segara.core.usecase.ledger;

import io.segara.domain.common.TenantId;

import java.util.List;
import java.util.Objects;

public record PostJournalEntryCommand(
        TenantId tenantId,
        String description,
        String reference,
        List<PostingLine> lines) {

    public PostJournalEntryCommand {
        Objects.requireNonNull(tenantId, "tenant id");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(lines, "lines");
        lines = List.copyOf(lines);
    }
}
