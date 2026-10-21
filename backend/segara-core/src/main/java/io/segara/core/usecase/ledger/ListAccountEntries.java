package io.segara.core.usecase.ledger;

import io.segara.core.port.AccountRepository;
import io.segara.core.port.JournalEntryRepository;
import io.segara.domain.common.AccountId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.NotFoundException;
import io.segara.domain.ledger.JournalEntry;

import java.util.List;
import java.util.Objects;

public class ListAccountEntries {

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;

    public ListAccountEntries(AccountRepository accounts, JournalEntryRepository entries) {
        this.accounts = Objects.requireNonNull(accounts, "account repository");
        this.entries = Objects.requireNonNull(entries, "journal entry repository");
    }

    public List<JournalEntry> execute(TenantId tenantId, AccountId accountId) {
        accounts.findById(tenantId, accountId)
                .orElseThrow(() -> NotFoundException.of("account", accountId));
        return entries.findForAccount(tenantId, accountId);
    }
}
