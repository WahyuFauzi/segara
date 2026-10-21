package io.segara.app.persistence.adapter;

import io.segara.app.persistence.entity.JournalEntryEntity;
import io.segara.app.persistence.repository.JournalEntryJpaRepository;
import io.segara.app.persistence.repository.LedgerLineJpaRepository;
import io.segara.core.port.JournalEntryRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
public class JournalEntryPersistenceAdapter implements JournalEntryRepository {

    private final JournalEntryJpaRepository entries;
    private final LedgerLineJpaRepository lines;

    public JournalEntryPersistenceAdapter(
            JournalEntryJpaRepository entries, LedgerLineJpaRepository lines) {
        this.entries = entries;
        this.lines = lines;
    }

    @Override
    public JournalEntry save(JournalEntry entry) {
        return entries.save(JournalEntryEntity.from(entry)).toDomain();
    }

    @Override
    public Optional<JournalEntry> findById(TenantId tenantId, JournalEntryId entryId) {
        return entries
                .findByTenantIdAndId(tenantId.value(), entryId.value())
                .map(JournalEntryEntity::toDomain);
    }

    @Override
    public List<JournalEntry> findForAccount(TenantId tenantId, AccountId accountId) {
        return entries.findForAccount(tenantId.value(), accountId.value()).stream()
                .map(JournalEntryEntity::toDomain)
                .toList();
    }

    @Override
    public List<JournalEntry> findForAccount(
            TenantId tenantId,
            AccountId accountId,
            Instant fromInclusive,
            Instant toExclusive) {
        return entries.findForAccountBetween(
                        tenantId.value(), accountId.value(), fromInclusive, toExclusive).stream()
                .map(JournalEntryEntity::toDomain)
                .toList();
    }

    @Override
    public List<LedgerLine> findLines(TenantId tenantId, AccountId accountId) {
        return lines.findByTenantIdAndAccountId(tenantId.value(), accountId.value()).stream()
                .map(line -> line.toDomain())
                .toList();
    }
}
