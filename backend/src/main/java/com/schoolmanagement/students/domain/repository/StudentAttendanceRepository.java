package com.schoolmanagement.students.domain.repository;

import com.schoolmanagement.students.domain.model.StudentAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StudentAttendanceRepository extends JpaRepository<StudentAttendance, UUID> {

    @Query("""
            select a from StudentAttendance a
            where a.student.id in :studentIds and a.date = :date and a.student.schoolId = :schoolId
            """)
    List<StudentAttendance> findForStudentsOn(@Param("schoolId") UUID schoolId,
                                              @Param("studentIds") Collection<UUID> studentIds,
                                              @Param("date") LocalDate date);

    @Query("""
            select a from StudentAttendance a
            where a.student.id = :studentId and a.date between :from and :to and a.student.schoolId = :schoolId
            order by a.date desc
            """)
    List<StudentAttendance> findForStudentBetween(@Param("schoolId") UUID schoolId, @Param("studentId") UUID studentId,
                                                  @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select a.student.id, a.status, count(a) from StudentAttendance a
            where a.student.id in :studentIds and a.date between :from and :to and a.student.schoolId = :schoolId
            group by a.student.id, a.status
            """)
    List<Object[]> countByStatus(@Param("schoolId") UUID schoolId, @Param("studentIds") Collection<UUID> studentIds,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to);
}
