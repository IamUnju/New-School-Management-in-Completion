package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.DisciplinaryRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DisciplinaryRecordRepository extends JpaRepository<DisciplinaryRecord, UUID> {

    @Query("""
            select r from DisciplinaryRecord r
            where r.student.id = :studentId and r.student.schoolId = :schoolId
            order by r.incidentDate desc, r.id desc
            """)
    List<DisciplinaryRecord> findForStudent(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId);

    @Query("""
            select r from DisciplinaryRecord r
            where r.id = :id and r.student.id = :studentId and r.student.schoolId = :schoolId
            """)
    Optional<DisciplinaryRecord> findOne(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId,
                                         @Param("id") UUID recordId);
}
