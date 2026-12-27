package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.TeacherAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeacherAssignmentRepository extends JpaRepository<TeacherAssignment, UUID> {

    @Query("""
            select a from TeacherAssignment a join fetch a.classSubject cs join fetch cs.subject s
            where s.schoolId = :schoolId and a.academicYearId = :yearId
              and (:employeeId is null or a.employeeId = :employeeId)
              and (:classId is null or cs.classId = :classId)
              and (:activeOnly = false or a.status = com.schoolmanagement.academics.domain.model.TeacherAssignment.Status.ACTIVE)
            order by s.name
            """)
    List<TeacherAssignment> search(@Param("schoolId") UUID schoolId, @Param("yearId") UUID academicYearId,
                                   @Param("employeeId") UUID employeeId, @Param("classId") UUID classId,
                                   @Param("activeOnly") boolean activeOnly);

    @Query("""
            select a from TeacherAssignment a join fetch a.classSubject cs join fetch cs.subject s
            where a.id = :id and s.schoolId = :schoolId
            """)
    Optional<TeacherAssignment> findOne(@Param("schoolId") UUID schoolId, @Param("id") UUID id);

    @Query("""
            select a from TeacherAssignment a
            where a.classSubject.id = :classSubjectId
              and ((:termId is null and a.termId is null) or a.termId = :termId)
            """)
    List<TeacherAssignment> findForSlot(@Param("classSubjectId") UUID classSubjectId, @Param("termId") UUID termId);

    @Query("""
            select count(a) > 0 from TeacherAssignment a
            where a.employeeId = :employeeId and a.classSubject.id = :classSubjectId
              and a.status = com.schoolmanagement.academics.domain.model.TeacherAssignment.Status.ACTIVE
            """)
    boolean isAssigned(@Param("employeeId") UUID employeeId, @Param("classSubjectId") UUID classSubjectId);
}
