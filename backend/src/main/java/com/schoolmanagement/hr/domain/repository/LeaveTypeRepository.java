package com.schoolmanagement.hr.domain.repository;

import com.schoolmanagement.hr.domain.model.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface LeaveTypeRepository extends JpaRepository<LeaveType, UUID> {

    List<LeaveType> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
