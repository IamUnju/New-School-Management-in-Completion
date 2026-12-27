package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.ExpenseRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Tenant-filtered. */
public interface ExpenseRecordRepository extends JpaRepository<ExpenseRecord, UUID> {

    boolean existsByRequestId(UUID requestId);

    @Query("""
            select e from ExpenseRecord e
            where e.date >= :from and e.date <= :to
              and (:categoryId is null or e.categoryId = :categoryId)
            """)
    Page<ExpenseRecord> search(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("categoryId") UUID categoryId,
                               Pageable pageable);

    /** SELECT ... FOR UPDATE: two payments of one expense never overpay it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExpenseRecord e where e.id = :id")
    Optional<ExpenseRecord> lock(@Param("id") UUID id);
}
