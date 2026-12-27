package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.FeeCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface FeeCategoryRepository extends JpaRepository<FeeCategory, UUID> {

    List<FeeCategory> findAllByOrderByNameAsc();

    Optional<FeeCategory> findByCode(String code);

    boolean existsByCode(String code);
}
