package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, UUID> {

    Optional<ExpenseCategory> findByName(String name);

    @Query("select c from ExpenseCategory c order by c.name")
    List<ExpenseCategory> findAllOrdered();
}
