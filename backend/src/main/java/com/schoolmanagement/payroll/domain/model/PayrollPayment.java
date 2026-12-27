package com.schoolmanagement.payroll.domain.model;

import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The payment of one payroll record (net pay to the employee's bank account). */
@Entity
@Table(schema = "payroll", name = "payroll_payments")
@AttributeOverride(name = "id", column = @Column(name = "payroll_payment_id"))
@Getter
public class PayrollPayment extends TenantOwnedEntity {

    @Column(name = "payroll_record_id", nullable = false, updatable = false)
    private UUID recordId;

    @Column(name = "payment_reference")
    private String reference;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @Column(name = "status", nullable = false)
    private String status;

    protected PayrollPayment() {
    }

    public PayrollPayment(UUID recordId, String reference, BigDecimal amount, LocalDate paymentDate) {
        this.recordId = recordId;
        this.reference = reference;
        this.amount = amount;
        this.paymentDate = paymentDate;
        this.status = "PAID";
    }
}
