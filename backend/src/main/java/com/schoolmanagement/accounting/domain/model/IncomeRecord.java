package com.schoolmanagement.accounting.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Income other than school fees (donations, sales ...). Posted at once: Dr cash/bank/mobile, Cr the category's account. */
@Entity
@Table(schema = "accounting", name = "income_records")
@AttributeOverride(name = "id", column = @Column(name = "income_id"))
@AuditedEntity
@Getter
public class IncomeRecord extends TenantOwnedEntity {

    @Column(name = "category_id", nullable = false, updatable = false)
    private UUID categoryId;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "income_date", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "description", updatable = false)
    private String description;

    @Column(name = "journal_id")
    private UUID journalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "received_into", nullable = false, updatable = false)
    private CashAccount receivedInto;

    @Column(name = "reference", updatable = false)
    private String reference;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected IncomeRecord() {
    }

    public IncomeRecord(UUID categoryId, BigDecimal amount, LocalDate date, String description, CashAccount receivedInto,
                        String reference, UUID createdBy, OffsetDateTime now) {
        this.categoryId = categoryId;
        this.amount = amount;
        this.date = date;
        this.description = description;
        this.receivedInto = receivedInto;
        this.reference = reference;
        this.createdBy = createdBy;
        this.createdAt = now;
    }

    public void posted(UUID journalId) {
        this.journalId = journalId;
    }
}
