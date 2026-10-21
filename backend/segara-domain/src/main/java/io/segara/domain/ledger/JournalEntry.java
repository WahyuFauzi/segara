package io.segara.domain.ledger;

import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.exceptions.UnbalancedEntryException;
import io.segara.domain.money.Asset;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable double-entry journal entry. An entry can only be created when its
 * lines balance per asset.
 */
public final class JournalEntry {

    private final JournalEntryId id;
    private final TenantId tenantId;
    private final String description;
    private final String reference;
    private final Instant postedAt;
    private final List<LedgerLine> lines;

    private JournalEntry(
            JournalEntryId id,
            TenantId tenantId,
            String description,
            String reference,
            Instant postedAt,
            List<LedgerLine> lines) {
        this.id = Objects.requireNonNull(id, "journal entry id");
        this.tenantId = Objects.requireNonNull(tenantId, "tenant id");
        this.postedAt = Objects.requireNonNull(postedAt, "posted at");
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("journal entry description must not be blank");
        }
        this.description = description.trim();
        this.reference = reference;
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("a journal entry needs at least two lines");
        }
        List<LedgerLine> copy = List.copyOf(lines);
        validateBalanced(copy);
        this.lines = copy;
    }

    public static JournalEntry post(
            TenantId tenantId,
            String description,
            String reference,
            Instant postedAt,
            List<LedgerLine> lines) {
        return new JournalEntry(
                JournalEntryId.random(), tenantId, description, reference, postedAt, lines);
    }

    public static JournalEntry restore(
            JournalEntryId id,
            TenantId tenantId,
            String description,
            String reference,
            Instant postedAt,
            List<LedgerLine> lines) {
        return new JournalEntry(id, tenantId, description, reference, postedAt, lines);
    }

    private static void validateBalanced(List<LedgerLine> lines) {
        Map<Asset, BigDecimal> sums = new LinkedHashMap<>();
        for (LedgerLine line : lines) {
            Objects.requireNonNull(line, "ledger line");
            sums.merge(line.amount().asset(), line.amount().amount(), BigDecimal::add);
        }
        sums.forEach((asset, sum) -> {
            if (sum.signum() != 0) {
                throw new UnbalancedEntryException(
                        "journal entry does not balance for " + asset.code() + ": " + sum);
            }
        });
    }

    public JournalEntryId id() {
        return id;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public String description() {
        return description;
    }

    public String reference() {
        return reference;
    }

    public Instant postedAt() {
        return postedAt;
    }

    public List<LedgerLine> lines() {
        return lines;
    }
}
