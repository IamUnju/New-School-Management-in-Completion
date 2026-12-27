package com.schoolmanagement.payroll.domain.repository;

import com.schoolmanagement.payroll.domain.model.PayrollPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Tenant-filtered. */
public interface PayrollPaymentRepository extends JpaRepository<PayrollPayment, UUID> {
}
