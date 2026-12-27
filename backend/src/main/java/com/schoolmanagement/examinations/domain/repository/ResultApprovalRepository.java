package com.schoolmanagement.examinations.domain.repository;

import com.schoolmanagement.examinations.domain.model.ResultApproval;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Approval history rows; written right after their (tenant-filtered) results were loaded. */
public interface ResultApprovalRepository extends JpaRepository<ResultApproval, UUID> {
}
