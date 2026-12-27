package com.schoolmanagement.timetable.domain.repository;

import com.schoolmanagement.timetable.domain.model.Period;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface PeriodRepository extends JpaRepository<Period, UUID> {

    @Query("select p from Period p order by p.levelId nulls first, p.sequenceNumber")
    List<Period> findAllOrdered();
}
