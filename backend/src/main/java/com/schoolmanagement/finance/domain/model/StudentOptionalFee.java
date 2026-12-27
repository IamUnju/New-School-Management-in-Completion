package com.schoolmanagement.finance.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/** A student subscribed to an OPTIONAL fee (transport, meals) for a year. */
@Entity
@Table(schema = "finance", name = "student_optional_fees")
@AttributeOverride(name = "id", column = @Column(name = "student_optional_fee_id"))
@AuditedEntity
@Getter
public class StudentOptionalFee extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false, updatable = false)
    private FeeCategory category;

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    protected StudentOptionalFee() {
    }

    public StudentOptionalFee(UUID studentId, FeeCategory category, UUID academicYearId) {
        this.studentId = studentId;
        this.category = category;
        this.academicYearId = academicYearId;
    }
}
