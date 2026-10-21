package io.segara.core.support;

import io.segara.core.port.JournalEntryRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryJournalEntryRepository implements JournalEntryRepository {

    private final Map<JournalEntryId, JournalEntry> entries = new LinkedHashMap<>();

    @Override
    public JournalEntry save(JournalEntry entry) {
        entries.put(entry.id(), entry);
        return entry;
    }

    @Override
    public Optional<JournalEntry> findById(TenantId tenantId, JournalEntryId entryId) {
        return Optional.ofNullable(entries.get(entryId))
                .filter(entry -> entry.tenantId().equals(tenantId));
    }

    @Override
    public List<JournalEntry> findForAccount(TenantId tenantId, AccountId accountId) {
        List<JournalEntry> result = new ArrayList<>();
        for (JournalEntry entry : entries.values()) {
            if (!entry.tenantId().equals(tenantId)) {
                continue;
            }
            boolean touchesAccount = entry.lines().stream()
                    .anyMatch(line -> line.accountId().equals(accountId));
            if (touchesAccount) {
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    @Override
    public List<LedgerLine> findLines(TenantId tenantId, AccountId accountId) {
        return entries.values().stream()
                .filter(entry -> entry.tenantId().equals(tenantId))
                .flatMap(entry -> entry.lines().stream())
                .filter(line -> line.accountId().equals(accountId))
                .toList();
    }

    @Override
    public List<JournalEntry> findForAccount(
            TenantId tenantId,
            AccountId accountId,
            Instant fromInclusive,
            Instant toExclusive) {
        return entries.values().stream()
                .filter(entry -> entry.tenantId().equals(tenantId))
                .filter(entry -> !entry.postedAt().isBefore(fromInclusive))
                .filter(entry -> entry.postedAt().isBefore(toExclusive))
                .filter(entry -> entry.lines().stream()
                        .anyMatch(line -> line.accountId().equals(accountId)))
                .toList();
    }

    public int size() {
        return entries.size();
    }
}
