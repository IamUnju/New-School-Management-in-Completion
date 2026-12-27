package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.ExaminationNumber;
import com.schoolmanagement.examinations.domain.model.ExaminationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ExaminationNumberRepository extends JpaRepository<ExaminationNumber, UUID> {

    Optional<ExaminationNumber> findByExaminationIdAndStudentId(UUID examinationId, UUID studentId);

    List<ExaminationNumber> findByExaminationId(UUID examinationId);

    long countByExaminationId(UUID examinationId);

    @EntityGraph(attributePaths = "examination")
    @Query("""
            select n from ExaminationNumber n
            where n.studentId = :studentId and n.status = 'ACTIVE' and n.examination.status in :statuses
            """)
    List<ExaminationNumber> findActiveOfStudentInExams(@Param("studentId") UUID studentId,
                                                       @Param("statuses") Collection<ExaminationStatus> statuses);

    @EntityGraph(attributePaths = "examination")
    @Query("select n from ExaminationNumber n where n.studentId = :studentId order by n.issuedAt desc")
    List<ExaminationNumber> findByStudent(@Param("studentId") UUID studentId);

    @EntityGraph(attributePaths = "examination")
    @Query("select n from ExaminationNumber n where n.reviewRequired = true order by n.issuedAt")
    List<ExaminationNumber> findAwaitingReview();
}
