package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.StudentSubjectSelection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StudentSubjectSelectionRepository extends JpaRepository<StudentSubjectSelection, UUID> {

    @Query("""
            select sel from StudentSubjectSelection sel join fetch sel.classSubject cs join fetch cs.subject s
            where sel.enrollmentId = :enrollmentId and s.schoolId = :schoolId
            """)
    List<StudentSubjectSelection> findForEnrollment(@Param("schoolId") UUID schoolId, @Param("enrollmentId") UUID enrollmentId);

    @Query("""
            select count(sel) from StudentSubjectSelection sel
            where sel.classSubject.id = :classSubjectId
            """)
    long countForClassSubject(@Param("classSubjectId") UUID classSubjectId);
}
