package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.StudentResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface StudentResultRepository extends JpaRepository<StudentResult, UUID> {

    List<StudentResult> findByExaminationId(UUID examinationId);

    List<StudentResult> findByExaminationIdAndClassId(UUID examinationId, UUID classId);

    List<StudentResult> findByExaminationIdAndStudentId(UUID examinationId, UUID studentId);

    @Query("select r from StudentResult r where r.examinationId = :examinationId and r.studentId in :studentIds")
    List<StudentResult> findForStudents(@Param("examinationId") UUID examinationId, @Param("studentIds") Collection<UUID> studentIds);
}
