package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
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

/** One charge of an invoice, with the discount/scholarship applied to it. */
@Entity
@Table(schema = "finance", name = "fee_invoice_items")
@AttributeOverride(name = "id", column = @Column(name = "invoice_item_id"))
@Getter
public class FeeInvoiceItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false, updatable = false)
    private FeeInvoice invoice;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false, updatable = false)
    private FeeCategory category;

    @Column(name = "description")
    private String description;

    @Column(name = "quantity", nullable = false)
    private BigDecimal quantity;

    @Column(name = "unit_amount", nullable = false)
    private BigDecimal unitAmount;

    @Column(name = "discount_amount", nullable = false)
    private BigDecimal discountAmount;

    @Column(name = "total_amount", nullable = false)
    private BigDecimal totalAmount;

    protected FeeInvoiceItem() {
    }

    FeeInvoiceItem(FeeInvoice invoice, FeeCategory category, String description, BigDecimal unitAmount,
                   BigDecimal discountAmount) {
        if (discountAmount.compareTo(unitAmount) > 0 || discountAmount.signum() < 0) {
            throw new BusinessRuleViolationException("INVALID_DISCOUNT", "A discount cannot exceed the charge.");
        }
        this.invoice = invoice;
        this.category = category;
        this.description = description;
        this.quantity = BigDecimal.ONE.setScale(2);
        this.unitAmount = unitAmount;
        this.discountAmount = discountAmount;
        this.totalAmount = Money.subtract(unitAmount, discountAmount);
    }
}
