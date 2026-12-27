package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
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

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * One student's mark (or competency grade) for an assessment, plus their online submission. Rows are DRAFT until the
 * sheet is submitted; ABSENT and EXEMPT rows never count in results. Audited (marks are sensitive).
 */
@Entity
@Table(schema = "examinations", name = "student_assessments")
@AttributeOverride(name = "id", column = @Column(name = "student_assessment_id"))
@AuditedEntity
@Getter
public class StudentAssessment extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false, updatable = false)
    private Assessment assessment;

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Column(name = "marks_obtained")
    private BigDecimal marksObtained;

    @Column(name = "competency_grade")
    private String competencyGrade;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MarkStatus status;

    @Column(name = "submission_url")
    private String submissionKey;

    @Column(name = "submission_name")
    private String submissionName;

    @Column(name = "turned_in_at")
    private OffsetDateTime turnedInAt;

    @Column(name = "teacher_comment")
    private String teacherComment;

    @Column(name = "entered_by")
    private UUID enteredByEmployee;

    @Column(name = "entered_by_user")
    private UUID enteredByUser;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected StudentAssessment() {
    }

    public StudentAssessment(Assessment assessment, UUID studentId, OffsetDateTime now) {
        this.assessment = Objects.requireNonNull(assessment);
        this.studentId = Objects.requireNonNull(studentId);
        this.status = MarkStatus.DRAFT;
        this.updatedAt = now;
    }

    @Override
    public UUID owningSchoolId() {
        return assessment.getSchoolId();
    }

    /**
     * Saves a draft mark.
     *
     * @param newStatus DRAFT (with marks or a competency grade, or empty), ABSENT or EXEMPT
     */
    public void record(MarkStatus newStatus, BigDecimal marks, String competency, String comment, UUID byEmployee,
                       UUID byUser, OffsetDateTime now) {
        if (newStatus == MarkStatus.SUBMITTED) {
            throw new BusinessRuleViolationException("USE_SUBMIT", "Marks are submitted for the whole sheet.");
        }
        if (newStatus == MarkStatus.DRAFT) {
            if (marks != null) {
                if (marks.signum() < 0 || marks.compareTo(assessment.getMaximumMarks()) > 0) {
                    throw new BusinessRuleViolationException("MARKS_OUT_OF_RANGE",
                            "Marks must be between 0 and " + assessment.getMaximumMarks().stripTrailingZeros().toPlainString() + ".");
                }
                if (marks.scale() > 2) {
                    throw new BusinessRuleViolationException("MARKS_OUT_OF_RANGE", "Marks can have at most two decimals.");
                }
            }
            this.marksObtained = marks;
            this.competencyGrade = competency == null || competency.isBlank() ? null : competency.trim();
        } else {
            this.marksObtained = null;
            this.competencyGrade = null;
        }
        this.status = newStatus;
        this.teacherComment = comment == null || comment.isBlank() ? null : comment.trim();
        this.enteredByEmployee = byEmployee;
        this.enteredByUser = byUser;
        this.updatedAt = now;
    }

    public boolean hasValue() {
        return marksObtained != null || competencyGrade != null;
    }

    /** DRAFT with a value → SUBMITTED; ABSENT and EXEMPT stay. */
    public void submit(OffsetDateTime now) {
        if (status == MarkStatus.DRAFT) {
            if (!hasValue()) {
                throw new BusinessRuleViolationException("MARKS_MISSING", "Every student needs a mark, or Absent / Exempt.");
            }
            status = MarkStatus.SUBMITTED;
        }
        submittedAt = now;
    }

    public void reopen() {
        if (status == MarkStatus.SUBMITTED) {
            status = MarkStatus.DRAFT;
        }
        submittedAt = null;
    }

    /** Counts in results: a submitted mark. */
    public boolean counts() {
        return status == MarkStatus.SUBMITTED && hasValue();
    }

    public void turnIn(String key, String name, OffsetDateTime now) {
        this.submissionKey = key;
        this.submissionName = name;
        this.turnedInAt = now;
        this.updatedAt = now;
    }
}
