package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.Employee;
import com.schoolmanagement.hr.domain.model.EmploymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    @EntityGraph(attributePaths = {"department", "position", "teacherProfile"})
    @Query("""
            select e from Employee e
            where (:q = '' or lower(e.firstName) like :q or lower(e.lastName) like :q
                   or lower(concat(e.firstName, ' ', e.lastName)) like :q or lower(e.employeeNumber) like :q
                   or e.phone like :q)
              and (:status is null or e.status = :status)
              and (:departmentId is null or e.department.id = :departmentId)
              and (:teachersOnly = false or e.teacherProfile is not null)
            """)
    Page<Employee> search(@Param("q") String likeOrEmpty, @Param("status") EmploymentStatus status,
                          @Param("departmentId") UUID departmentId, @Param("teachersOnly") boolean teachersOnly,
                          Pageable pageable);

    @EntityGraph(attributePaths = {"department", "position", "teacherProfile"})
    @Query("select e from Employee e where e.id = :id")
    Optional<Employee> findDetailed(@Param("id") UUID id);

    @EntityGraph(attributePaths = "teacherProfile")
    @Query("select e from Employee e where e.teacherProfile is not null order by e.firstName, e.lastName")
    List<Employee> findTeachers();

    @EntityGraph(attributePaths = "teacherProfile")
    List<Employee> findByIdIn(Collection<UUID> ids);

    Optional<Employee> findByUserId(UUID userId);

    /** Employees on the payroll (ACTIVE or ON_LEAVE), by number. */
    @EntityGraph(attributePaths = "department")
    @Query("select e from Employee e where e.status in ('ACTIVE', 'ON_LEAVE') order by e.employeeNumber")
    List<Employee> findEmployed();
}
