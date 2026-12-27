package com.schoolmanagement.timetable.domain.repository;

import com.schoolmanagement.timetable.domain.model.TimetableVersion;
import com.schoolmanagement.timetable.domain.model.VersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface TimetableVersionRepository extends JpaRepository<TimetableVersion, UUID> {

    @Query("""
            select v from TimetableVersion v
            where (:yearId is null or v.academicYearId = :yearId)
            order by v.generatedAt desc
            """)
    List<TimetableVersion> search(@Param("yearId") UUID academicYearId);

    @Query("""
            select v from TimetableVersion v
            where v.status = :status and v.academicYearId = :yearId
              and ((:termId is null and v.termId is null) or v.termId = :termId)
            """)
    List<TimetableVersion> findByStatus(@Param("yearId") UUID academicYearId, @Param("termId") UUID termId,
                                        @Param("status") VersionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from TimetableVersion v where v.id = :id")
    Optional<TimetableVersion> lockById(@Param("id") UUID id);
}
