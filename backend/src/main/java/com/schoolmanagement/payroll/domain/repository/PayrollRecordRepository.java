package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.PayrollRecord;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface PayrollRecordRepository extends JpaRepository<PayrollRecord, UUID> {

    @EntityGraph(attributePaths = "items")
    @Query("select r from PayrollRecord r where r.run.id = :runId order by r.employeeNumber")
    List<PayrollRecord> findByRun(@Param("runId") UUID runId);

    @EntityGraph(attributePaths = {"items", "run", "run.period"})
    @Query("select r from PayrollRecord r where r.id = :id")
    Optional<PayrollRecord> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"run", "run.period"})
    @Query("select r from PayrollRecord r where r.employeeId = :employeeId and r.run.status = 'PAID' order by r.run.period.startDate desc")
    List<PayrollRecord> findPaidOfEmployee(@Param("employeeId") UUID employeeId);

    @Modifying
    @Query("delete from PayrollRecordItem i where i.record.id in (select r.id from PayrollRecord r where r.run.id = :runId)")
    void deleteItemsOfRun(@Param("runId") UUID runId);

    @Modifying
    @Query("delete from PayrollRecord r where r.run.id = :runId")
    void deleteByRun(@Param("runId") UUID runId);
}
