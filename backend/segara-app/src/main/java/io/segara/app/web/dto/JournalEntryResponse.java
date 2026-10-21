package io.segara.app.web.dto;

import io.segara.domain.ledger.JournalEntry;

import java.time.Instant;
import java.util.List;

public record JournalEntryResponse(
        String id,
        String tenantId,
        String description,
        String reference,
        Instant postedAt,
        List<LedgerLineResponse> lines) {

    public static JournalEntryResponse from(JournalEntry entry) {
        return new JournalEntryResponse(
                entry.id().toString(),
                entry.tenantId().toString(),
                entry.description(),
                entry.reference(),
                entry.postedAt(),
                entry.lines().stream().map(LedgerLineResponse::from).toList());
    }
}
