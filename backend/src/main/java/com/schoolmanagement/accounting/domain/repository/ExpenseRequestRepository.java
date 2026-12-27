package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.ExpenseRequest;
import com.schoolmanagement.accounting.domain.model.ExpenseRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ExpenseRequestRepository extends JpaRepository<ExpenseRequest, UUID> {

    @Query("""
            select r from ExpenseRequest r
            where (:status is null or r.status = :status) and (:requestedBy is null or r.requestedBy = :requestedBy)
            """)
    Page<ExpenseRequest> search(@Param("status") ExpenseRequestStatus status, @Param("requestedBy") UUID requestedBy,
                                Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ExpenseRequest r where r.id = :id")
    Optional<ExpenseRequest> lock(@Param("id") UUID id);
}
