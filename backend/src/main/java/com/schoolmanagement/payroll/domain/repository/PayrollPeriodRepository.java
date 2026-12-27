package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.PayrollPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tenant-filtered. */
public interface PayrollPeriodRepository extends JpaRepository<PayrollPeriod, UUID> {

    List<PayrollPeriod> findAllByOrderByStartDateDesc();

    boolean existsByStartDate(LocalDate startDate);
}
