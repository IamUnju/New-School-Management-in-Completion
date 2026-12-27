package com.schoolmanagement.academics.domain.repository;

import com.schoolmanagement.academics.domain.model.AcademicCalendar;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface AcademicCalendarRepository extends JpaRepository<AcademicCalendar, UUID> {

    @EntityGraph(attributePaths = "items")
    @Query("select c from AcademicCalendar c where (:yearId is null or c.academicYearId = :yearId) order by c.name")
    List<AcademicCalendar> search(@Param("yearId") UUID academicYearId);

    @EntityGraph(attributePaths = "items")
    @Query("select c from AcademicCalendar c where c.id = :id")
    Optional<AcademicCalendar> findDetailed(@Param("id") UUID id);
}
