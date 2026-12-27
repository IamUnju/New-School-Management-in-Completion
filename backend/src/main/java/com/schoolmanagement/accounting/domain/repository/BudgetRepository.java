package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.Budget;
import com.schoolmanagement.accounting.domain.model.BudgetStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    @Query("select b from Budget b order by b.createdAt desc")
    List<Budget> findAllNewestFirst();

    @EntityGraph(attributePaths = "items")
    @Query("select b from Budget b where b.id = :id")
    Optional<Budget> findDetailed(@Param("id") UUID id);

    boolean existsByAcademicYearIdAndStatus(UUID academicYearId, BudgetStatus status);
}
