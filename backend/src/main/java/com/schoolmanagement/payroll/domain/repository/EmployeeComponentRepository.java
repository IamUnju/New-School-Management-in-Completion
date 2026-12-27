package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.EmployeeComponent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface EmployeeComponentRepository extends JpaRepository<EmployeeComponent, UUID> {

    @EntityGraph(attributePaths = "component")
    @Query("select c from EmployeeComponent c where c.employeeId = :employeeId order by c.effectiveFrom desc")
    List<EmployeeComponent> findOfEmployee(@Param("employeeId") UUID employeeId);

    @EntityGraph(attributePaths = "component")
    @Query("select c from EmployeeComponent c")
    List<EmployeeComponent> findAllWithComponent();
}
