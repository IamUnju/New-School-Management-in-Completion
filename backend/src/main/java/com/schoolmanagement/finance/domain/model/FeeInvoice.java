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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A term (or annual) invoice. The total is the sum of its items, set at issue and never edited; the balance is
 * derived from allocations (finance.v_invoice_balances). Status follows the payments allocated to it.
 */
@Entity
@Table(schema = "finance", name = "fee_invoices")
@AttributeOverride(name = "id", column = @Column(name = "invoice_id"))
@AuditedEntity
@Getter
public class FeeInvoice extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private StudentFeeAccount account;

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "term_id", updatable = false)
    private UUID termId;

    @Column(name = "invoice_number", nullable = false, updatable = false)
    private String invoiceNumber;

    @Column(name = "invoice_date", nullable = false, updatable = false)
    private LocalDate invoiceDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "total_amount", nullable = false, updatable = false)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private InvoiceStatus status;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("description")
    private List<FeeInvoiceItem> items = new ArrayList<>();

    protected FeeInvoice() {
    }

    /** A line computed by the invoice calculator. */
    public record Line(FeeCategory category, String description, BigDecimal unitAmount, BigDecimal discountAmount) {
    }

    public FeeInvoice(StudentFeeAccount account, UUID academicYearId, UUID termId, String invoiceNumber,
                      LocalDate invoiceDate, LocalDate dueDate, List<Line> lines) {
        if (lines.isEmpty()) {
            throw new BusinessRuleViolationException("NO_CHARGES", "An invoice needs at least one charge.");
        }
        this.account = account;
        this.studentId = account.getStudentId();
        this.academicYearId = academicYearId;
        this.termId = termId;
        this.invoiceNumber = invoiceNumber;
        this.invoiceDate = invoiceDate;
        this.dueDate = dueDate;
        lines.forEach(line -> items.add(new FeeInvoiceItem(this, line.category(), line.description(),
                Money.normalize(line.unitAmount()), Money.normalize(line.discountAmount()))));
        this.totalAmount = Money.sum(items.stream().map(FeeInvoiceItem::getTotalAmount).toList());
        this.status = totalAmount.signum() == 0 ? InvoiceStatus.PAID : InvoiceStatus.ISSUED;
    }

    public BigDecimal discountTotal() {
        return Money.sum(items.stream().map(FeeInvoiceItem::getDiscountAmount).toList());
    }

    /** Status from the amount currently paid (confirmed allocations). */
    public void refreshStatus(BigDecimal paid) {
        if (status == InvoiceStatus.CANCELLED) {
            return;
        }
        BigDecimal p = Money.normalize(paid);
        if (p.compareTo(totalAmount) >= 0) {
            status = InvoiceStatus.PAID;
        } else if (p.signum() > 0) {
            status = InvoiceStatus.PARTIALLY_PAID;
        } else {
            status = InvoiceStatus.ISSUED;
        }
    }

    /** Cancels an invoice that has received no payment (the service checks allocations). */
    public void cancel() {
        if (status == InvoiceStatus.CANCELLED) {
            throw new BusinessRuleViolationException("ALREADY_CANCELLED", "The invoice is already cancelled.");
        }
        status = InvoiceStatus.CANCELLED;
    }

    public boolean isOpen() {
        return status == InvoiceStatus.ISSUED || status == InvoiceStatus.PARTIALLY_PAID;
    }
}
