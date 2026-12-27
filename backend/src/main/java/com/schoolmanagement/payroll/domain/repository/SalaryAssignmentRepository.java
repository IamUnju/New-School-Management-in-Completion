package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.SalaryAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface SalaryAssignmentRepository extends JpaRepository<SalaryAssignment, UUID> {

    @EntityGraph(attributePaths = "structure")
    @Query("select a from SalaryAssignment a where a.employeeId = :employeeId order by a.effectiveFrom desc")
    List<SalaryAssignment> findOfEmployee(@Param("employeeId") UUID employeeId);

    @EntityGraph(attributePaths = "structure")
    @Query("select a from SalaryAssignment a order by a.effectiveFrom desc")
    List<SalaryAssignment> findAllWithStructure();
}
