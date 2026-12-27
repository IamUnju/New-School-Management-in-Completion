package com.schoolmanagement.finance.domain.repository;

import com.schoolmanagement.finance.domain.model.FeeDiscount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface FeeDiscountRepository extends JpaRepository<FeeDiscount, UUID> {

    List<FeeDiscount> findByStudentId(UUID studentId);

    List<FeeDiscount> findByStudentIdIn(Collection<UUID> studentIds);
}
