package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.PayrollRun;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface PayrollRunRepository extends JpaRepository<PayrollRun, UUID> {

    @EntityGraph(attributePaths = "period")
    @Query("select r from PayrollRun r order by r.period.startDate desc, r.runNumber desc")
    List<PayrollRun> findAllWithPeriod();

    @EntityGraph(attributePaths = "period")
    @Query("select r from PayrollRun r where r.id = :id")
    Optional<PayrollRun> findDetailed(@Param("id") UUID id);

    /** SELECT ... FOR UPDATE: calculation, approval and payment of one run never interleave. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PayrollRun r where r.id = :id")
    Optional<PayrollRun> lock(@Param("id") UUID id);

    @Query("select r from PayrollRun r where r.period.id = :periodId order by r.runNumber")
    List<PayrollRun> findByPeriod(@Param("periodId") UUID periodId);
}
