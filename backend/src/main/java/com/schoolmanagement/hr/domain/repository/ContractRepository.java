package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.EmployeeContract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Callers load the (tenant-filtered) employee first, or pass the school explicitly. */
public interface ContractRepository extends JpaRepository<EmployeeContract, UUID> {

    @Query("select c from EmployeeContract c where c.employee.id = :employeeId order by c.startDate desc")
    List<EmployeeContract> findByEmployee(@Param("employeeId") UUID employeeId);

    @Query("""
            select c from EmployeeContract c join fetch c.employee e
            where e.schoolId = :schoolId and c.status = 'ACTIVE' and c.endDate is not null and c.endDate <= :until
            order by c.endDate
            """)
    List<EmployeeContract> findExpiring(@Param("schoolId") UUID schoolId, @Param("until") LocalDate until);
}
