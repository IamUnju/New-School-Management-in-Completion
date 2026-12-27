package com.schoolmanagement.events.domain.repository;

import com.schoolmanagement.events.domain.model.SchoolHoliday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface SchoolHolidayRepository extends JpaRepository<SchoolHoliday, UUID> {

    @Query("select h from SchoolHoliday h where h.startDate <= :to and h.endDate >= :from order by h.startDate")
    List<SchoolHoliday> findOverlapping(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select h from SchoolHoliday h order by h.startDate desc")
    List<SchoolHoliday> findAllNewestFirst();
}
