package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.StudentAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Not tenant-filtered itself (no school_id): callers load the assessment first (tenant-filtered) and pass its id.
 */
public interface StudentAssessmentRepository extends JpaRepository<StudentAssessment, UUID> {

    @Query("select m from StudentAssessment m where m.assessment.id = :assessmentId")
    List<StudentAssessment> findByAssessment(@Param("assessmentId") UUID assessmentId);

    @Query("select m from StudentAssessment m where m.assessment.id in :assessmentIds")
    List<StudentAssessment> findByAssessments(@Param("assessmentIds") Collection<UUID> assessmentIds);

    @Query("select m from StudentAssessment m where m.assessment.id = :assessmentId and m.studentId = :studentId")
    Optional<StudentAssessment> findOne(@Param("assessmentId") UUID assessmentId, @Param("studentId") UUID studentId);

    @Query("select count(m) from StudentAssessment m where m.assessment.id = :assessmentId")
    long countByAssessment(@Param("assessmentId") UUID assessmentId);
}
