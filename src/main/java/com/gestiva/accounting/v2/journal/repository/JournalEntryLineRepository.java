package com.gestiva.accounting.v2.journal.repository;

import com.gestiva.accounting.v2.journal.entity.JournalEntryLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;

import java.util.List;

public interface JournalEntryLineRepository extends JpaRepository<JournalEntryLine, Long> {

    // =====================================================
    // METODI ESISTENTI - COMPATIBILITÀ
    // =====================================================

    List<JournalEntryLine> findByTenantIdAndJournalEntryIdOrderByLineNoAsc(
            Long tenantId,
            Long journalEntryId
    );

    List<JournalEntryLine> findByTenantIdAndAccountIdOrderByJournalEntryIdAscLineNoAsc(
            Long tenantId,
            Long accountId
    );

    List<JournalEntryLine> findByTenantIdAndJournalEntryIdIn(
            Long tenantId,
            List<Long> journalEntryIds
    );

    List<JournalEntryLine> findByTenantIdAndAccountIdAndJournalEntryIdInOrderByJournalEntryIdAscLineNoAsc(
            Long tenantId,
            Long accountId,
            List<Long> entryIds
    );

    // =====================================================
    // GESTIVA V2 - METODI MULTI-SOCIETÀ
    // =====================================================

    // Righe appartenenti a una registrazione specifica
    List<JournalEntryLine> findByTenantIdAndCompanyIdAndJournalEntryIdOrderByLineNoAsc(
            Long tenantId,
            Long companyId,
            Long journalEntryId
    );

    // Movimenti di un conto appartenente a una società
    List<JournalEntryLine> findByTenantIdAndCompanyIdAndAccountIdOrderByJournalEntryIdAscLineNoAsc(
            Long tenantId,
            Long companyId,
            Long accountId
    );

    // Righe di più registrazioni della stessa società
    List<JournalEntryLine> findByTenantIdAndCompanyIdAndJournalEntryIdIn(
            Long tenantId,
            Long companyId,
            List<Long> journalEntryIds
    );

    // Movimenti di un conto relativi a un insieme di registrazioni
    List<JournalEntryLine> findByTenantIdAndCompanyIdAndAccountIdAndJournalEntryIdInOrderByJournalEntryIdAscLineNoAsc(
            Long tenantId,
            Long companyId,
            Long accountId,
            List<Long> entryIds
    );

    @Query("""
            select l from JournalEntryLine l
            where l.tenantId = :tenantId and l.companyId = :companyId
              and exists (select e.id from JournalEntry e
                  where e.id = l.journalEntryId
                    and e.tenantId = :tenantId and e.companyId = :companyId
                    and e.posted = true and e.entryDate <= :dateTo)
            order by l.journalEntryId, l.lineNo, l.id
            """)
    List<JournalEntryLine> findPostedLinesThrough(
            @Param("tenantId") Long tenantId, @Param("companyId") Long companyId,
            @Param("dateTo") LocalDate dateTo);

    // A line without its own scoped header has no reliable accounting date.
    @Query("""
            select count(l) from JournalEntryLine l
            where l.tenantId = :tenantId and l.companyId = :companyId
              and not exists (select e.id from JournalEntry e
                  where e.id = l.journalEntryId
                    and e.tenantId = :tenantId and e.companyId = :companyId)
            """)
    long countUnlinkedScopedLines(
            @Param("tenantId") Long tenantId, @Param("companyId") Long companyId);

    // Integrity guard only: no foreign row contents are returned.
    @Query("""
            select count(l) from JournalEntryLine l, JournalEntry e
            where l.journalEntryId = e.id
              and e.tenantId = :tenantId and e.companyId = :companyId
              and e.posted = true and e.entryDate <= :dateTo
              and (l.tenantId is null or l.companyId is null
                   or l.tenantId <> :tenantId or l.companyId <> :companyId)
            """)
    long countForeignLinesForPostedEntriesThrough(
            @Param("tenantId") Long tenantId, @Param("companyId") Long companyId,
            @Param("dateTo") LocalDate dateTo);
}
