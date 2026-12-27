package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.FinancialPeriod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface FinancialPeriodRepository extends JpaRepository<FinancialPeriod, UUID> {

    @Query("select p from FinancialPeriod p where p.startDate <= :date and p.endDate >= :date")
    Optional<FinancialPeriod> findContaining(@Param("date") LocalDate date);

    /** SELECT ... FOR UPDATE: postings into a period and closing it never interleave. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from FinancialPeriod p where p.id = :id")
    Optional<FinancialPeriod> lock(@Param("id") UUID id);

    /**
     * Creates a monthly period unless the school already has one starting that day. Race-free: two postings arriving
     * together in a new month both succeed, one inserts and the other waits for it and then does nothing.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            insert into accounting.financial_periods (period_id, school_id, period_name, start_date, end_date, status)
            values (:id, :schoolId, :name, :start, :end, 'OPEN')
            on conflict (school_id, start_date) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("schoolId") UUID schoolId, @Param("name") String name,
                       @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("select count(p) > 0 from FinancialPeriod p where p.startDate <= :end and p.endDate >= :start")
    boolean overlaps(@Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("select p from FinancialPeriod p order by p.startDate desc")
    List<FinancialPeriod> findAllNewestFirst();
}
