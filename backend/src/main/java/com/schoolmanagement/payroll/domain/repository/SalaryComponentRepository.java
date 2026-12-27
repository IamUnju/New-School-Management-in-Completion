package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.SalaryComponent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface SalaryComponentRepository extends JpaRepository<SalaryComponent, UUID> {

    @EntityGraph(attributePaths = "rates")
    @Query("select c from SalaryComponent c order by c.sortOrder, c.code")
    List<SalaryComponent> findAllWithRates();

    @EntityGraph(attributePaths = "rates")
    @Query("select c from SalaryComponent c where c.id = :id")
    Optional<SalaryComponent> findDetailed(@Param("id") UUID id);

    Optional<SalaryComponent> findByCode(String code);

    boolean existsByCode(String code);
}
