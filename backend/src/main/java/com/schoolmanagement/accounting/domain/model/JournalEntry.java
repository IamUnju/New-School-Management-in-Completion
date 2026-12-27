package com.schoolmanagement.accounting.domain.model;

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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A double-entry journal. It is built with its lines and posted at once: a posted journal balances (also enforced by
 * a database trigger), never changes, and can only be cancelled by a reversing journal.
 */
@Entity
@Table(schema = "accounting", name = "journal_entries")
@AttributeOverride(name = "id", column = @Column(name = "journal_id"))
@AuditedEntity
@Getter
public class JournalEntry extends TenantOwnedEntity {

    @Column(name = "period_id", nullable = false, updatable = false)
    private UUID periodId;

    @Column(name = "reference_number", nullable = false, updatable = false)
    private String referenceNumber;

    @Column(name = "transaction_date", nullable = false, updatable = false)
    private LocalDate transactionDate;

    @Column(name = "description", updatable = false)
    private String description;

    @Column(name = "source_module", updatable = false)
    private String sourceModule;

    @Column(name = "source_id", updatable = false)
    private UUID sourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private JournalStatus status;

    @Column(name = "posted_at")
    private OffsetDateTime postedAt;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "reversal_of", updatable = false)
    private UUID reversalOf;

    @OneToMany(mappedBy = "journal", cascade = CascadeType.PERSIST)
    @OrderBy("lineOrder")
    private List<JournalLine> lines = new ArrayList<>();

    protected JournalEntry() {
    }

    public JournalEntry(UUID periodId, String referenceNumber, LocalDate transactionDate, String description,
                        String sourceModule, UUID sourceId, UUID reversalOf, UUID createdBy, OffsetDateTime now) {
        this.periodId = periodId;
        this.referenceNumber = referenceNumber;
        this.transactionDate = transactionDate;
        this.description = description == null ? null : description.trim();
        this.sourceModule = sourceModule;
        this.sourceId = sourceId;
        this.reversalOf = reversalOf;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.status = JournalStatus.DRAFT;
    }

    /** Adds a debit (positive amount) or credit line; zero amounts are skipped. */
    public void debit(UUID accountId, BigDecimal amount, String lineDescription) {
        addLine(accountId, amount, true, lineDescription);
    }

    public void credit(UUID accountId, BigDecimal amount, String lineDescription) {
        addLine(accountId, amount, false, lineDescription);
    }

    private void addLine(UUID accountId, BigDecimal amount, boolean debit, String lineDescription) {
        if (status != JournalStatus.DRAFT) {
            throw new BusinessRuleViolationException("JOURNAL_POSTED", "A posted journal cannot change; reverse it instead.");
        }
        if (amount == null || amount.signum() == 0) {
            return;
        }
        if (amount.signum() < 0) {
            throw new BusinessRuleViolationException("JOURNAL_NEGATIVE", "Journal amounts must be positive.");
        }
        BigDecimal value = amount.setScale(2, RoundingMode.HALF_UP);
        lines.add(new JournalLine(this, accountId, debit ? value : Money.ZERO, debit ? Money.ZERO : value, lineDescription,
                (short) lines.size()));
    }

    public BigDecimal totalDebit() {
        return lines.stream().map(JournalLine::getDebit).reduce(Money.ZERO, BigDecimal::add);
    }

    public BigDecimal totalCredit() {
        return lines.stream().map(JournalLine::getCredit).reduce(Money.ZERO, BigDecimal::add);
    }

    /** Posts the journal: it needs at least two lines and equal, non-zero debits and credits. */
    public void post(OffsetDateTime at) {
        if (status != JournalStatus.DRAFT) {
            throw new BusinessRuleViolationException("JOURNAL_POSTED", "The journal is already posted.");
        }
        if (lines.size() < 2) {
            throw new BusinessRuleViolationException("JOURNAL_LINES", "A journal needs at least one debit and one credit line.");
        }
        BigDecimal debit = totalDebit();
        if (debit.signum() == 0 || debit.compareTo(totalCredit()) != 0) {
            throw new BusinessRuleViolationException("JOURNAL_UNBALANCED",
                    "The journal does not balance: debits " + debit.toPlainString() + ", credits " + totalCredit().toPlainString() + ".");
        }
        status = JournalStatus.POSTED;
        postedAt = at;
    }

    /** Marks a posted journal as cancelled by the reversing journal. */
    public void markReversed() {
        if (status != JournalStatus.POSTED) {
            throw new BusinessRuleViolationException("JOURNAL_NOT_POSTED", "Only a posted journal can be reversed.");
        }
        status = JournalStatus.REVERSED;
    }

    public List<JournalLine> getLines() {
        return Collections.unmodifiableList(lines);
    }
}
