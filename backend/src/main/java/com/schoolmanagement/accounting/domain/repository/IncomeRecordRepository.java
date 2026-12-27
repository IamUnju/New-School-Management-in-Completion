package com.schoolmanagement.accounting.domain.repository;

import com.schoolmanagement.accounting.domain.model.IncomeRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.UUID;

/** Tenant-filtered. */
public interface IncomeRecordRepository extends JpaRepository<IncomeRecord, UUID> {

    @Query("""
            select i from IncomeRecord i
            where i.date >= :from and i.date <= :to
              and (:categoryId is null or i.categoryId = :categoryId)
            """)
    Page<IncomeRecord> search(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("categoryId") UUID categoryId,
                              Pageable pageable);
}
