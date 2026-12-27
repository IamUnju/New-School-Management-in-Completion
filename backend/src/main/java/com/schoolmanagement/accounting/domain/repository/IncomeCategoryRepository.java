package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.IncomeCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface IncomeCategoryRepository extends JpaRepository<IncomeCategory, UUID> {

    Optional<IncomeCategory> findByName(String name);

    @Query("select c from IncomeCategory c order by c.name")
    List<IncomeCategory> findAllOrdered();
}
