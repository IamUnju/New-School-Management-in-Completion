package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** A computed subject result of one student in one examination. Recomputed until it is published. */
@Entity
@Table(schema = "examinations", name = "student_results")
@AttributeOverride(name = "id", column = @Column(name = "result_id"))
@AuditedEntity
@Getter
public class StudentResult extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Column(name = "examination_id", nullable = false, updatable = false)
    private UUID examinationId;

    @Column(name = "subject_id", nullable = false, updatable = false)
    private UUID subjectId;

    @Column(name = "class_id")
    private UUID classId;

    @Column(name = "grade_level_id")
    private UUID gradeLevelId;

    @Column(name = "total_marks")
    private BigDecimal totalMarks;

    @Column(name = "percentage")
    private BigDecimal percentage;

    @Column(name = "grade")
    private String grade;

    @Column(name = "points")
    private BigDecimal points;

    @Column(name = "subject_position")
    private Short subjectPosition;

    @Column(name = "assessments_count")
    private Short assessmentsCount;

    @Column(name = "teacher_comment")
    private String teacherComment;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false)
    private ResultStatus status;

    @Column(name = "computed_at")
    private OffsetDateTime computedAt;

    protected StudentResult() {
    }

    public StudentResult(UUID studentId, UUID examinationId, UUID subjectId) {
        this.studentId = studentId;
        this.examinationId = examinationId;
        this.subjectId = subjectId;
        this.status = ResultStatus.PENDING;
    }

    /** Stores newly computed values; the result goes back to PENDING (it must be approved again). */
    public void computed(UUID newClassId, UUID newGradeLevelId, BigDecimal newPercentage, String newGrade, BigDecimal newPoints,
                         int assessments, Integer position, OffsetDateTime now) {
        if (status == ResultStatus.PUBLISHED) {
            throw new BusinessRuleViolationException("RESULTS_PUBLISHED", "Published results cannot be recomputed.");
        }
        this.classId = newClassId;
        this.gradeLevelId = newGradeLevelId;
        this.percentage = newPercentage;
        this.totalMarks = newPercentage;
        this.grade = newGrade;
        this.points = newPoints;
        this.assessmentsCount = (short) assessments;
        this.subjectPosition = position == null ? null : position.shortValue();
        this.status = ResultStatus.PENDING;
        this.computedAt = now;
    }

    public void decide(ResultStatus decision) {
        if (status == ResultStatus.PUBLISHED) {
            throw new BusinessRuleViolationException("RESULTS_PUBLISHED", "Published results cannot change.");
        }
        this.status = decision;
    }

    public void publish() {
        if (status != ResultStatus.APPROVED) {
            throw new BusinessRuleViolationException("RESULTS_NOT_APPROVED", "Only approved results can be published.");
        }
        this.status = ResultStatus.PUBLISHED;
    }
}
