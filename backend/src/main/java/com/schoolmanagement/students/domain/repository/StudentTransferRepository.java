package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.StudentTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StudentTransferRepository extends JpaRepository<StudentTransfer, UUID> {

    @Query("""
            select t from StudentTransfer t
            where t.student.id = :studentId and t.student.schoolId = :schoolId
            order by t.transferDate desc, t.id desc
            """)
    List<StudentTransfer> findHistory(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId);
}
