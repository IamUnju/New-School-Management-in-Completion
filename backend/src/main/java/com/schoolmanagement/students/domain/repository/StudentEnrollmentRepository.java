package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.EnrollmentStatus;
import com.schoolmanagement.students.domain.model.StudentEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Enrollments have no school_id: every query is restricted to the current school through the student
 * ({@code schoolId} parameter), in addition to callers loading the student or class through the tenant filter.
 */
public interface StudentEnrollmentRepository extends JpaRepository<StudentEnrollment, UUID> {

    @Query("""
            select e from StudentEnrollment e
            where e.student.id = :studentId and e.student.schoolId = :schoolId
            order by e.enrollmentDate desc
            """)
    List<StudentEnrollment> findHistory(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId);

    @Query("""
            select e from StudentEnrollment e
            where e.student.id = :studentId and e.academicYearId = :yearId and e.student.schoolId = :schoolId
            """)
    Optional<StudentEnrollment> findForYear(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId,
                                            @Param("yearId") UUID academicYearId);

    @Query("""
            select e from StudentEnrollment e join fetch e.student s
            where e.id = :id and s.schoolId = :schoolId
            """)
    Optional<StudentEnrollment> findOne(@Param("schoolId") UUID schoolId, @Param("id") UUID enrollmentId);

    @Query("""
            select e from StudentEnrollment e
            where e.student.id = :studentId and e.status = com.schoolmanagement.students.domain.model.EnrollmentStatus.ACTIVE and e.student.schoolId = :schoolId
            order by e.enrollmentDate desc
            """)
    List<StudentEnrollment> findActive(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId);

    @Query("""
            select e from StudentEnrollment e
            where e.student.id in :studentIds and e.academicYearId = :yearId and e.student.schoolId = :schoolId
            """)
    List<StudentEnrollment> findForStudents(@Param("schoolId") UUID schoolId, @Param("studentIds") Collection<UUID> studentIds,
                                            @Param("yearId") UUID academicYearId);

    @Query("""
            select e from StudentEnrollment e join fetch e.student s
            where e.classId = :classId and e.status = com.schoolmanagement.students.domain.model.EnrollmentStatus.ACTIVE and s.schoolId = :schoolId
            order by s.firstName, s.lastName
            """)
    List<StudentEnrollment> findActiveInClass(@Param("schoolId") UUID schoolId, @Param("classId") UUID classId);

    @Query("""
            select e from StudentEnrollment e join fetch e.student s
            where e.academicYearId = :yearId and e.status = :status and s.schoolId = :schoolId
            order by s.firstName, s.lastName
            """)
    List<StudentEnrollment> findByYearAndStatus(@Param("schoolId") UUID schoolId, @Param("yearId") UUID academicYearId,
                                                @Param("status") EnrollmentStatus status);

    @Query("""
            select e.classId, count(e) from StudentEnrollment e
            where e.academicYearId = :yearId and e.status = com.schoolmanagement.students.domain.model.EnrollmentStatus.ACTIVE and e.student.schoolId = :schoolId
            group by e.classId
            """)
    List<Object[]> countActiveByClass(@Param("schoolId") UUID schoolId, @Param("yearId") UUID academicYearId);
}
