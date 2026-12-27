package com.schoolmanagement.timetable.domain.repository;

import com.schoolmanagement.timetable.domain.model.TimetableEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Entries are reached through their version (school-owned). */
public interface TimetableEntryRepository extends JpaRepository<TimetableEntry, UUID> {

    @Query("""
            select e from TimetableEntry e join fetch e.period join fetch e.version v
            where v.id = :versionId and v.schoolId = :schoolId
            """)
    List<TimetableEntry> findForVersion(@Param("schoolId") UUID schoolId, @Param("versionId") UUID versionId);

    @Query("""
            select e from TimetableEntry e join fetch e.period join fetch e.version v
            where e.id = :id and v.schoolId = :schoolId
            """)
    Optional<TimetableEntry> findOne(@Param("schoolId") UUID schoolId, @Param("id") UUID entryId);

    @Query("select count(e) from TimetableEntry e where e.version.id = :versionId")
    long countForVersion(@Param("versionId") UUID versionId);

    @Query("select count(e) > 0 from TimetableEntry e where e.period.id = :periodId")
    boolean usesPeriod(@Param("periodId") UUID periodId);
}
