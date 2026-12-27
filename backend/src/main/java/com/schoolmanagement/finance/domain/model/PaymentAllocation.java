package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;

/** The part of a payment applied to one invoice. */
@Entity
@Table(schema = "finance", name = "payment_allocations")
@AttributeOverride(name = "id", column = @Column(name = "allocation_id"))
@AuditedEntity
@Getter
public class PaymentAllocation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false, updatable = false)
    private FeeInvoice invoice;

    @Column(name = "allocated_amount", nullable = false)
    private BigDecimal amount;

    protected PaymentAllocation() {
    }

    PaymentAllocation(Payment payment, FeeInvoice invoice, BigDecimal amount) {
        this.payment = payment;
        this.invoice = invoice;
        this.amount = amount;
    }

    void increase(BigDecimal value) {
        this.amount = Money.add(amount, value);
    }
}
