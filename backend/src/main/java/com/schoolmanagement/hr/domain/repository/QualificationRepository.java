package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.EmployeeQualification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Callers load the (tenant-filtered) employee first. */
public interface QualificationRepository extends JpaRepository<EmployeeQualification, UUID> {

    @Query("select q from EmployeeQualification q where q.employee.id = :employeeId order by q.completionYear desc nulls last")
    List<EmployeeQualification> findByEmployee(@Param("employeeId") UUID employeeId);
}
