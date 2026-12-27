package com.schoolmanagement.timetable.domain.repository;

import com.schoolmanagement.timetable.domain.model.TimetableException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TimetableExceptionRepository extends JpaRepository<TimetableException, UUID> {

    @Query("""
            select x from TimetableException x join fetch x.entry e join fetch e.period join fetch e.version v
            where x.date = :date and v.schoolId = :schoolId
            """)
    List<TimetableException> findOnDate(@Param("schoolId") UUID schoolId, @Param("date") LocalDate date);

    @Query("""
            select x from TimetableException x join fetch x.entry e join fetch e.version v
            where x.id = :id and v.schoolId = :schoolId
            """)
    Optional<TimetableException> findOne(@Param("schoolId") UUID schoolId, @Param("id") UUID id);

    @Query("select count(x) > 0 from TimetableException x where x.entry.id = :entryId and x.date = :date")
    boolean exists(@Param("entryId") UUID entryId, @Param("date") LocalDate date);
}
