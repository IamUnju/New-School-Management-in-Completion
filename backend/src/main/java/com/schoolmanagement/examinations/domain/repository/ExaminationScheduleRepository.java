package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.ExaminationSchedule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Callers load the (tenant-filtered) examination first. */
public interface ExaminationScheduleRepository extends JpaRepository<ExaminationSchedule, UUID> {

    @EntityGraph(attributePaths = "examinationSubject")
    @Query("""
            select s from ExaminationSchedule s where s.examinationSubject.examination.id = :examinationId
            order by s.date, s.startTime
            """)
    List<ExaminationSchedule> findByExamination(@Param("examinationId") UUID examinationId);

    /** Papers of the school sitting between two dates (reminders, calendar). */
    @EntityGraph(attributePaths = {"examinationSubject", "examinationSubject.examination"})
    @Query("""
            select s from ExaminationSchedule s
            where s.examinationSubject.examination.schoolId = :schoolId and s.date between :from and :to
            order by s.date, s.startTime
            """)
    List<ExaminationSchedule> findBetween(@Param("schoolId") java.util.UUID schoolId, @Param("from") java.time.LocalDate from,
                                          @Param("to") java.time.LocalDate to);
}
