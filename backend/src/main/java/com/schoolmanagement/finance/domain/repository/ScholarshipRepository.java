package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.Scholarship;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface ScholarshipRepository extends JpaRepository<Scholarship, UUID> {

    List<Scholarship> findAllByOrderByNameAsc();
}
