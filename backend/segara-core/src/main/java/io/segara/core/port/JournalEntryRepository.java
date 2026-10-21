package io.segara.core.port;

import io.segara.domain.common.AccountId;
import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface JournalEntryRepository {

    JournalEntry save(JournalEntry entry);

    Optional<JournalEntry> findById(TenantId tenantId, JournalEntryId entryId);

    List<JournalEntry> findForAccount(TenantId tenantId, AccountId accountId);

    /**
     * Journal entries touching an account whose posting time falls in
     * {@code [fromInclusive, toExclusive)}. Used by reconciliation.
     */
    List<JournalEntry> findForAccount(
            TenantId tenantId,
            AccountId accountId,
            Instant fromInclusive,
            Instant toExclusive);

    /**
     * Raw signed ledger lines for an account. Balances are derived by summing
     * these lines; no mutable balance is stored.
     */
    List<LedgerLine> findLines(TenantId tenantId, AccountId accountId);
}
