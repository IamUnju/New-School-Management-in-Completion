package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.JournalEntry;
import com.schoolmanagement.accounting.domain.model.JournalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {

    /** The live (not reversed) journal of a source document. */
    @Query("select j from JournalEntry j where j.sourceModule = :module and j.sourceId = :sourceId and j.status = 'POSTED'")
    Optional<JournalEntry> findPostedBySource(@Param("module") String module, @Param("sourceId") UUID sourceId);

    boolean existsBySourceModuleAndSourceId(String sourceModule, UUID sourceId);

    boolean existsByReversalOf(UUID reversalOf);

    Optional<JournalEntry> findByReversalOf(UUID reversalOf);

    @EntityGraph(attributePaths = "lines")
    @Query("select j from JournalEntry j where j.id = :id")
    Optional<JournalEntry> findDetailed(@Param("id") UUID id);

    @Query("""
            select j from JournalEntry j
            where j.transactionDate >= :from and j.transactionDate <= :to
              and (:module is null or j.sourceModule = :module) and (:status is null or j.status = :status)
              and (:text is null or lower(j.referenceNumber) like :text or lower(j.description) like :text)
            """)
    Page<JournalEntry> search(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("module") String module,
                              @Param("status") JournalStatus status, @Param("text") String text, Pageable pageable);

    long countByPeriodId(UUID periodId);
}
