package io.segara.app.persistence.entity;

import io.segara.domain.common.JournalEntryId;
import io.segara.domain.common.TenantId;
import io.segara.domain.ledger.JournalEntry;
import io.segara.domain.ledger.LedgerLine;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
public class JournalEntryEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "reference")
    private String reference;

    @Column(name = "posted_at", nullable = false)
    private Instant postedAt;

    @OneToMany(
            mappedBy = "journalEntry",
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.EAGER)
    @OrderBy("lineIndex ASC")
    private List<LedgerLineEntity> lines = new ArrayList<>();

    protected JournalEntryEntity() {
    }

    public static JournalEntryEntity from(JournalEntry entry) {
        JournalEntryEntity entity = new JournalEntryEntity();
        entity.id = entry.id().value();
        entity.tenantId = entry.tenantId().value();
        entity.description = entry.description();
        entity.reference = entry.reference();
        entity.postedAt = entry.postedAt();
        for (int index = 0; index < entry.lines().size(); index++) {
            entity.lines.add(LedgerLineEntity.from(entity, entry.lines().get(index), index));
        }
        return entity;
    }

    public JournalEntry toDomain() {
        List<LedgerLine> mapped = lines.stream()
                .map(LedgerLineEntity::toDomain)
                .toList();
        return JournalEntry.restore(
                new JournalEntryId(id),
                new TenantId(tenantId),
                description,
                reference,
                postedAt,
                mapped);
    }

    public UUID getId() {
        return id;
    }

    public UUID getTenantId() {
        return tenantId;
    }
}
