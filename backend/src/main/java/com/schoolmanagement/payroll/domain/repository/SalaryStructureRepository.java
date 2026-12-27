package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.SalaryStructure;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface SalaryStructureRepository extends JpaRepository<SalaryStructure, UUID> {

    @EntityGraph(attributePaths = {"components", "components.component"})
    @Query("select s from SalaryStructure s order by s.name")
    List<SalaryStructure> findAllDetailed();

    @EntityGraph(attributePaths = {"components", "components.component"})
    @Query("select s from SalaryStructure s where s.id = :id")
    Optional<SalaryStructure> findDetailed(@Param("id") UUID id);

    boolean existsByNameIgnoreCase(String name);
}
