package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.Money;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Money received for a student (manual entry or gateway callback). It is split over invoices by allocations;
 * any part not yet allocated is credit that pays the next invoice. A confirmed payment always has a receipt.
 * Reversal sets REVERSED, removes the allocations and records who reversed it and why.
 */
@Entity
@Table(schema = "finance", name = "payments")
@AttributeOverride(name = "id", column = @Column(name = "payment_id"))
@AuditedEntity
@Getter
public class Payment extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Column(name = "payment_reference", nullable = false, updatable = false)
    private String reference;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false, updatable = false)
    private OffsetDateTime paymentDate;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "payment_method_id", nullable = false, updatable = false)
    private PaymentMethod method;

    @Column(name = "payer_phone")
    private String payerPhone;

    @Column(name = "payer_name")
    private String payerName;

    @Column(name = "received_by", updatable = false)
    private UUID receivedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PaymentStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PaymentAllocation> allocations = new ArrayList<>();

    @OneToOne(mappedBy = "payment", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private PaymentReceipt receipt;

    @OneToOne(mappedBy = "payment", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private PaymentReversal reversal;

    protected Payment() {
    }

    /** A confirmed payment. {@code receivedBy} is null when it arrived automatically (gateway). */
    public Payment(UUID studentId, String reference, BigDecimal amount, OffsetDateTime paymentDate, PaymentMethod method,
                   String payerPhone, String payerName, UUID receivedBy) {
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleViolationException("INVALID_AMOUNT", "The amount must be more than zero.");
        }
        if (reference == null || reference.isBlank() || reference.trim().length() > 100) {
            throw new BusinessRuleViolationException("REFERENCE_REQUIRED", "The payment reference is required (max 100 characters).");
        }
        this.studentId = studentId;
        this.reference = reference.trim();
        this.amount = Money.normalize(amount);
        this.paymentDate = paymentDate;
        this.method = method;
        this.payerPhone = payerPhone;
        this.payerName = payerName == null || payerName.isBlank() ? null : payerName.trim();
        this.receivedBy = receivedBy;
        this.status = PaymentStatus.CONFIRMED;
    }

    @PrePersist
    void prePersistPayment() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }

    public void allocate(FeeInvoice invoice, BigDecimal value) {
        requireConfirmed();
        if (value.signum() <= 0 || value.compareTo(unallocated()) > 0) {
            throw new BusinessRuleViolationException("INVALID_ALLOCATION", "The allocation exceeds the unallocated amount.");
        }
        for (PaymentAllocation existing : allocations) {
            if (existing.getInvoice().equals(invoice)) {
                existing.increase(value);
                return;
            }
        }
        allocations.add(new PaymentAllocation(this, invoice, Money.normalize(value)));
    }

    public BigDecimal allocatedTotal() {
        return Money.sum(allocations.stream().map(PaymentAllocation::getAmount).toList());
    }

    /** Credit not yet allocated to an invoice (zero for reversed payments). */
    public BigDecimal unallocated() {
        return status == PaymentStatus.CONFIRMED ? Money.subtract(amount, allocatedTotal()) : Money.ZERO;
    }

    public void issueReceipt(String receiptNumber, OffsetDateTime at) {
        if (receipt != null) {
            throw new BusinessRuleViolationException("RECEIPT_EXISTS", "The payment already has a receipt.");
        }
        receipt = new PaymentReceipt(this, receiptNumber, at);
    }

    public Optional<PaymentReceipt> receipt() {
        return Optional.ofNullable(receipt);
    }

    /** Reverses the payment; returns the invoices that lost allocations (their status must be refreshed). */
    public List<FeeInvoice> reverse(String reversalReference, String reason, UUID reversedBy, OffsetDateTime at) {
        requireConfirmed();
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "A reason is required to reverse a payment.");
        }
        List<FeeInvoice> affected = allocations.stream().map(PaymentAllocation::getInvoice).toList();
        allocations.clear();
        status = PaymentStatus.REVERSED;
        reversal = new PaymentReversal(this, reversalReference, reason.trim(), reversedBy, at);
        return affected;
    }

    public boolean isConfirmed() {
        return status == PaymentStatus.CONFIRMED;
    }

    private void requireConfirmed() {
        if (status != PaymentStatus.CONFIRMED) {
            throw new BusinessRuleViolationException("PAYMENT_NOT_CONFIRMED", "The payment is " + status.name().toLowerCase() + ".");
        }
    }
}
