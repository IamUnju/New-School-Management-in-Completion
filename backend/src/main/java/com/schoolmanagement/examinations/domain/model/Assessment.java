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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * An assessment of one class subject in a term: an assignment (instructions, attachment, due date, online
 * submission), a test, or a main-examination paper (linked to an examination; marks only for students holding an
 * ACTIVE examination number). Marks are entered as DRAFT and submitted for the whole sheet at once.
 */
@Entity
@Table(schema = "examinations", name = "assessments")
@AttributeOverride(name = "id", column = @Column(name = "assessment_id"))
@AuditedEntity
@Getter
public class Assessment extends TenantOwnedEntity {

    @Column(name = "class_subject_id", nullable = false, updatable = false)
    private UUID classSubjectId;

    @Column(name = "term_id", nullable = false, updatable = false)
    private UUID termId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_type_id", nullable = false)
    private AssessmentType assessmentType;

    @Column(name = "examination_id", updatable = false)
    private UUID examinationId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "instructions")
    private String instructions;

    @Column(name = "attachment_url")
    private String attachmentKey;

    @Column(name = "attachment_name")
    private String attachmentName;

    @Column(name = "assessment_date")
    private LocalDate assessmentDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "maximum_marks", nullable = false)
    private BigDecimal maximumMarks;

    @Column(name = "weight_percentage")
    private BigDecimal weightPercentage;

    @Column(name = "created_by")
    private UUID createdByEmployee;

    @Column(name = "created_by_user")
    private UUID createdByUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AssessmentStatus status;

    @Column(name = "accepts_submissions", nullable = false)
    private boolean acceptsSubmissions;

    @Column(name = "marks_submitted_at")
    private OffsetDateTime marksSubmittedAt;

    @Column(name = "marks_submitted_by")
    private UUID marksSubmittedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Assessment() {
    }

    public record Details(String title, String instructions, LocalDate assessmentDate, LocalDate dueDate,
                          BigDecimal maximumMarks, BigDecimal weightPercentage, boolean acceptsSubmissions) {
    }

    public Assessment(UUID classSubjectId, UUID termId, AssessmentType type, UUID examinationId, Details details,
                      UUID createdByEmployee, UUID createdByUser, OffsetDateTime now) {
        this.classSubjectId = Objects.requireNonNull(classSubjectId);
        this.termId = Objects.requireNonNull(termId);
        this.assessmentType = Objects.requireNonNull(type);
        this.examinationId = examinationId;
        this.createdByEmployee = createdByEmployee;
        this.createdByUser = createdByUser;
        this.createdAt = now;
        this.status = AssessmentStatus.DRAFT;
        apply(details);
    }

    /** A main-examination paper: marks need an ACTIVE examination number. */
    public boolean isExaminationPaper() {
        return examinationId != null;
    }

    public boolean marksSubmitted() {
        return marksSubmittedAt != null;
    }

    public void update(AssessmentType type, Details details) {
        if (isExaminationPaper() && !type.equals(assessmentType)) {
            throw new BusinessRuleViolationException("PAPER_TYPE_FIXED", "The type of an examination paper cannot change.");
        }
        if (marksSubmitted() && details.maximumMarks().compareTo(maximumMarks) != 0) {
            throw new BusinessRuleViolationException("MARKS_SUBMITTED",
                    "Marks are already submitted: reopen the marks before changing the maximum marks.");
        }
        this.assessmentType = type;
        apply(details);
    }

    private void apply(Details d) {
        if (d.title() == null || d.title().isBlank() || d.title().trim().length() > 200) {
            throw new BusinessRuleViolationException("TITLE_REQUIRED", "The title is required (max 200 characters).");
        }
        if (d.maximumMarks() == null || d.maximumMarks().signum() <= 0 || d.maximumMarks().compareTo(new BigDecimal("9999")) > 0) {
            throw new BusinessRuleViolationException("INVALID_MAXIMUM", "Maximum marks must be more than 0.");
        }
        if (d.weightPercentage() != null && (d.weightPercentage().signum() < 0 || d.weightPercentage().compareTo(new BigDecimal("100")) > 0)) {
            throw new BusinessRuleViolationException("INVALID_WEIGHT", "A weight must be between 0 and 100.");
        }
        if (d.assessmentDate() != null && d.dueDate() != null && d.dueDate().isBefore(d.assessmentDate())) {
            throw new BusinessRuleViolationException("INVALID_DATES", "The due date cannot be before the assessment date.");
        }
        if (d.acceptsSubmissions() && isExaminationPaper()) {
            throw new BusinessRuleViolationException("PAPER_NO_SUBMISSIONS", "Examination papers do not take online submissions.");
        }
        this.title = d.title().trim();
        this.instructions = d.instructions() == null || d.instructions().isBlank() ? null : d.instructions().trim();
        this.assessmentDate = d.assessmentDate();
        this.dueDate = d.dueDate();
        this.maximumMarks = d.maximumMarks();
        this.weightPercentage = d.weightPercentage();
        this.acceptsSubmissions = d.acceptsSubmissions();
    }

    public void attach(String key, String name) {
        this.attachmentKey = key;
        this.attachmentName = name;
    }

    public void publish() {
        if (status != AssessmentStatus.DRAFT) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE", "Only a draft can be published.");
        }
        status = AssessmentStatus.PUBLISHED;
    }

    public void close() {
        if (status == AssessmentStatus.CLOSED) {
            return;
        }
        status = AssessmentStatus.CLOSED;
    }

    /** Students may turn in work while the assignment is published and takes submissions. */
    public boolean open() {
        return status == AssessmentStatus.PUBLISHED && acceptsSubmissions;
    }

    public void marksSubmitted(UUID by, OffsetDateTime at) {
        this.marksSubmittedAt = at;
        this.marksSubmittedBy = by;
    }

    public void reopenMarks() {
        if (!marksSubmitted()) {
            throw new BusinessRuleViolationException("MARKS_NOT_SUBMITTED", "The marks are not submitted yet.");
        }
        this.marksSubmittedAt = null;
        this.marksSubmittedBy = null;
    }
}
