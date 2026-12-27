package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.ReportCard;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ReportCardRepository extends JpaRepository<ReportCard, UUID> {

    @EntityGraph(attributePaths = "comments")
    List<ReportCard> findByExaminationId(UUID examinationId);

    @EntityGraph(attributePaths = "comments")
    List<ReportCard> findByExaminationIdAndClassId(UUID examinationId, UUID classId);

    @EntityGraph(attributePaths = "comments")
    Optional<ReportCard> findByExaminationIdAndStudentId(UUID examinationId, UUID studentId);

    @EntityGraph(attributePaths = "comments")
    @Query("select r from ReportCard r where r.id = :id")
    Optional<ReportCard> findDetailed(@Param("id") UUID id);

    @Query("select r from ReportCard r where r.studentId = :studentId and r.status = 'PUBLISHED' order by r.publishedAt desc")
    List<ReportCard> findPublishedOfStudent(@Param("studentId") UUID studentId);
}
