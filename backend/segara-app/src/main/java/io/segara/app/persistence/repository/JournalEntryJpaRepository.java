package io.segara.app.persistence.repository;

import io.segara.app.persistence.entity.JournalEntryEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JournalEntryJpaRepository extends JpaRepository<JournalEntryEntity, UUID> {

    @EntityGraph(attributePaths = "lines")
    Optional<JournalEntryEntity> findByTenantIdAndId(UUID tenantId, UUID id);

    @EntityGraph(attributePaths = "lines")
    @Query("""
            select e
            from JournalEntryEntity e
            where e.tenantId = :tenantId
              and exists (
                  select 1 from LedgerLineEntity l
                  where l.journalEntry = e and l.accountId = :accountId
              )
            order by e.postedAt desc
            """)
    List<JournalEntryEntity> findForAccount(
            @Param("tenantId") UUID tenantId, @Param("accountId") UUID accountId);

    @EntityGraph(attributePaths = "lines")
    @Query("""
            select distinct e
            from JournalEntryEntity e
            join e.lines l
            where e.tenantId = :tenantId
              and l.accountId = :accountId
              and e.postedAt >= :fromInclusive
              and e.postedAt < :toExclusive
            order by e.postedAt asc
            """)
    List<JournalEntryEntity> findForAccountBetween(
            @Param("tenantId") UUID tenantId,
            @Param("accountId") UUID accountId,
            @Param("fromInclusive") Instant fromInclusive,
            @Param("toExclusive") Instant toExclusive);
}
