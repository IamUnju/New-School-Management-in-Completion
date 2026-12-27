package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.Assessment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface AssessmentRepository extends JpaRepository<Assessment, UUID> {

    @EntityGraph(attributePaths = "assessmentType")
    @Query("select a from Assessment a where a.id = :id")
    Optional<Assessment> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = "assessmentType")
    @Query("""
            select a from Assessment a
            where a.termId = :termId and a.classSubjectId in :classSubjectIds
            order by a.assessmentDate desc nulls last, a.createdAt desc
            """)
    List<Assessment> findForClassSubjects(@Param("termId") UUID termId, @Param("classSubjectIds") Collection<UUID> classSubjectIds);

    @EntityGraph(attributePaths = "assessmentType")
    @Query("select a from Assessment a where a.termId = :termId")
    List<Assessment> findByTerm(@Param("termId") UUID termId);

    @EntityGraph(attributePaths = "assessmentType")
    List<Assessment> findByExaminationId(UUID examinationId);

    Optional<Assessment> findByExaminationIdAndClassSubjectId(UUID examinationId, UUID classSubjectId);

    long countByExaminationId(UUID examinationId);
}
