package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.StudentDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentDocumentRepository extends JpaRepository<StudentDocument, UUID> {

    @Query("""
            select d from StudentDocument d
            where d.student.id = :studentId and d.student.schoolId = :schoolId
            order by d.uploadedAt desc
            """)
    List<StudentDocument> findForStudent(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId);

    @Query("""
            select d from StudentDocument d
            where d.id = :id and d.student.id = :studentId and d.student.schoolId = :schoolId
            """)
    Optional<StudentDocument> findOne(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId,
                                      @Param("id") UUID documentId);
}
