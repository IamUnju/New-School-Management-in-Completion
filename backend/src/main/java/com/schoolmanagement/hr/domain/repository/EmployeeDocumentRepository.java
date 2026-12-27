package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.EmployeeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/** Callers load the (tenant-filtered) employee first. */
public interface EmployeeDocumentRepository extends JpaRepository<EmployeeDocument, UUID> {

    @Query("select d from EmployeeDocument d where d.employee.id = :employeeId order by d.uploadedAt desc")
    List<EmployeeDocument> findByEmployee(@Param("employeeId") UUID employeeId);
}
