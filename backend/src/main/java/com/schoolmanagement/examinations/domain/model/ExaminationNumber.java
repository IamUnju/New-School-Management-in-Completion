package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A student's number for an examination (one per student and examination). Issued automatically when fees clear,
 * or by a Head Teacher's override with a reason. Never deleted: a reversal flags it for review, and the Head
 * Teacher keeps or cancels it.
 */
@Entity
@Table(schema = "examinations", name = "examination_numbers")
@AttributeOverride(name = "id", column = @Column(name = "examination_number_id"))
@AuditedEntity
@Getter
public class ExaminationNumber extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "examination_id", nullable = false, updatable = false)
    private Examination examination;

    @Column(name = "grade_level_id", updatable = false)
    private UUID gradeLevelId;

    @Column(name = "examination_number", nullable = false, updatable = false)
    private String number;

    @Column(name = "issued_at", nullable = false)
    private OffsetDateTime issuedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ExaminationNumberStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "issued_via", nullable = false)
    private IssuedVia issuedVia;

    @Column(name = "override_by")
    private UUID overrideBy;

    @Column(name = "override_reason")
    private String overrideReason;

    @Column(name = "review_required", nullable = false)
    private boolean reviewRequired;

    @Column(name = "review_reason")
    private String reviewReason;

    protected ExaminationNumber() {
    }

    private ExaminationNumber(Examination examination, UUID studentId, UUID gradeLevelId, String number, OffsetDateTime at,
                              IssuedVia via, UUID overrideBy, String overrideReason) {
        this.examination = examination;
        this.studentId = studentId;
        this.gradeLevelId = gradeLevelId;
        this.number = number;
        this.issuedAt = at;
        this.status = ExaminationNumberStatus.ACTIVE;
        this.issuedVia = via;
        this.overrideBy = overrideBy;
        this.overrideReason = overrideReason;
    }

    public static ExaminationNumber automatic(Examination examination, UUID studentId, UUID gradeLevelId, String number,
                                              OffsetDateTime at) {
        return new ExaminationNumber(examination, studentId, gradeLevelId, number, at, IssuedVia.AUTO_PAYMENT, null, null);
    }

    public static ExaminationNumber override(Examination examination, UUID studentId, UUID gradeLevelId, String number,
                                             OffsetDateTime at, UUID by, String reason) {
        return new ExaminationNumber(examination, studentId, gradeLevelId, number, at, IssuedVia.MANUAL_OVERRIDE, by,
                requireReason(reason));
    }

    public boolean isActive() {
        return status == ExaminationNumberStatus.ACTIVE;
    }

    /** A payment was reversed and the fees no longer meet the rule: the Head Teacher must decide. */
    public void flagForReview(String reason) {
        if (isActive() && issuedVia == IssuedVia.AUTO_PAYMENT) {
            this.reviewRequired = true;
            this.reviewReason = reason;
        }
    }

    /** Keeps the number after review. */
    public void keep() {
        requireReview();
        this.reviewRequired = false;
    }

    /** Cancels the number (after review or by the Head Teacher's decision). */
    public void cancel(String reason) {
        if (!isActive()) {
            throw new BusinessRuleViolationException("ALREADY_CANCELLED", "The examination number is already cancelled.");
        }
        this.status = ExaminationNumberStatus.CANCELLED;
        this.reviewRequired = false;
        this.reviewReason = requireReason(reason);
    }

    /** Re-activates a cancelled number by override (the same number is kept). */
    public void reinstate(UUID by, String reason, OffsetDateTime at) {
        if (isActive()) {
            throw new BusinessRuleViolationException("ALREADY_ISSUED", "The student already holds examination number " + number + ".");
        }
        this.status = ExaminationNumberStatus.ACTIVE;
        this.issuedVia = IssuedVia.MANUAL_OVERRIDE;
        this.overrideBy = by;
        this.overrideReason = requireReason(reason);
        this.issuedAt = at;
        this.reviewRequired = false;
        this.reviewReason = null;
    }

    private void requireReview() {
        if (!reviewRequired) {
            throw new BusinessRuleViolationException("NO_REVIEW", "This examination number is not waiting for review.");
        }
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.trim().length() < 5) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Give a reason (at least 5 characters).");
        }
        return reason.trim();
    }
}
