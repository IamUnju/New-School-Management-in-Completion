package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.Examination;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ExaminationRepository extends JpaRepository<Examination, UUID> {

    @EntityGraph(attributePaths = "clearanceRules")
    @Query("select e from Examination e where e.id = :id")
    Optional<Examination> findDetailed(@Param("id") UUID id);

    /** SELECT ... FOR UPDATE: serialises exam-number issuing for one examination. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Examination e where e.id = :id")
    Optional<Examination> lock(@Param("id") UUID id);

    @EntityGraph(attributePaths = "clearanceRules")
    @Query("""
            select e from Examination e
            where (:yearId is null or e.academicYearId = :yearId) and (:termId is null or e.termId = :termId)
            order by e.startDate desc nulls last, e.name
            """)
    List<Examination> search(@Param("yearId") UUID academicYearId, @Param("termId") UUID termId);

    @Query("select e.id from Examination e where e.status in :statuses order by e.startDate")
    List<UUID> findIdsByStatusIn(@Param("statuses") Collection<ExaminationStatus> statuses);
}
