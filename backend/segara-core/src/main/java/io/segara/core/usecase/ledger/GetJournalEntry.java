package io.segara.core.usecase.ledger;

import io.segara.core.port.JournalEntryRepository;
import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.JournalEntry;

import java.util.Objects;

public class GetJournalEntry {

    private final JournalEntryRepository entries;

    public GetJournalEntry(JournalEntryRepository entries) {
        this.entries = Objects.requireNonNull(entries, "journal entry repository");
    }

    public JournalEntry execute(TenantId tenantId, JournalEntryId entryId) {
        return entries.findById(tenantId, entryId)
                .orElseThrow(() -> NotFoundException.of("journal entry", entryId));
    }
}
