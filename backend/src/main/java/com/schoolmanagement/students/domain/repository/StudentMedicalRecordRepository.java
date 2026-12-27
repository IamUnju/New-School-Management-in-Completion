package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.StudentMedicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentMedicalRecordRepository extends JpaRepository<StudentMedicalRecord, UUID> {

    @Query("""
            select m from StudentMedicalRecord m
            where m.student.id = :studentId and m.student.schoolId = :schoolId
            order by m.recordedAt desc
            """)
    List<StudentMedicalRecord> findForStudent(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId);

    @Query("""
            select m from StudentMedicalRecord m
            where m.id = :id and m.student.id = :studentId and m.student.schoolId = :schoolId
            """)
    Optional<StudentMedicalRecord> findOne(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId,
                                           @Param("id") UUID recordId);
}
