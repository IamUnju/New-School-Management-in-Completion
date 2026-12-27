package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The overall result of one student in one examination: average, grade, points and division of the best N subjects,
 * class and grade-level positions, attendance, comments. Parents and students see it only once PUBLISHED.
 */
@Entity
@Table(schema = "examinations", name = "report_cards")
@AttributeOverride(name = "id", column = @Column(name = "report_card_id"))
@AuditedEntity
@Getter
public class ReportCard extends TenantOwnedEntity {

    @Column(name = "student_id", nullable = false, updatable = false)
    private UUID studentId;

    @Column(name = "examination_id", nullable = false, updatable = false)
    private UUID examinationId;

    @Column(name = "class_id")
    private UUID classId;

    @Column(name = "grade_level_id")
    private UUID gradeLevelId;

    @Column(name = "overall_average")
    private BigDecimal average;

    @Column(name = "overall_grade")
    private String grade;

    @Column(name = "total_points")
    private BigDecimal totalPoints;

    @Column(name = "division")
    private String division;

    @Column(name = "subjects_count")
    private Short subjectsCount;

    @Column(name = "class_position")
    private Short classPosition;

    @Column(name = "class_size")
    private Short classSize;

    @Column(name = "grade_level_position")
    private Short gradeLevelPosition;

    @Column(name = "grade_level_size")
    private Short gradeLevelSize;

    @Column(name = "days_present")
    private Short daysPresent;

    @Column(name = "days_absent")
    private Short daysAbsent;

    @Column(name = "file_url")
    private String fileKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReportCardStatus status;

    @Column(name = "generated_at")
    private OffsetDateTime computedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    @OneToMany(mappedBy = "reportCard", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ReportCardComment> comments = new LinkedHashSet<>();

    protected ReportCard() {
    }

    public ReportCard(UUID studentId, UUID examinationId) {
        this.studentId = Objects.requireNonNull(studentId);
        this.examinationId = Objects.requireNonNull(examinationId);
        this.status = ReportCardStatus.DRAFT;
    }

    public record Values(UUID classId, UUID gradeLevelId, BigDecimal average, String grade, BigDecimal totalPoints,
                         String division, int subjects, Integer classPosition, int classSize, Integer gradeLevelPosition,
                         int gradeLevelSize, int daysPresent, int daysAbsent) {
    }

    /** New computed values: back to DRAFT, previous approval cleared. */
    public void computed(Values v, OffsetDateTime now) {
        requireNotPublished();
        this.classId = v.classId();
        this.gradeLevelId = v.gradeLevelId();
        this.average = v.average();
        this.grade = v.grade();
        this.totalPoints = v.totalPoints();
        this.division = v.division();
        this.subjectsCount = (short) v.subjects();
        this.classPosition = v.classPosition() == null ? null : v.classPosition().shortValue();
        this.classSize = (short) v.classSize();
        this.gradeLevelPosition = v.gradeLevelPosition() == null ? null : v.gradeLevelPosition().shortValue();
        this.gradeLevelSize = (short) v.gradeLevelSize();
        this.daysPresent = (short) v.daysPresent();
        this.daysAbsent = (short) v.daysAbsent();
        this.status = ReportCardStatus.DRAFT;
        this.approvedBy = null;
        this.approvedAt = null;
        this.rejectionReason = null;
        this.computedAt = now;
    }

    public void approve(UUID by, OffsetDateTime now) {
        if (status != ReportCardStatus.DRAFT) {
            throw new BusinessRuleViolationException("INVALID_STATUS_CHANGE", "Only computed (draft) results can be approved.");
        }
        this.status = ReportCardStatus.APPROVED;
        this.approvedBy = by;
        this.approvedAt = now;
        this.rejectionReason = null;
    }

    public void reject(String reason) {
        requireNotPublished();
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "Give the reason for sending the results back.");
        }
        this.status = ReportCardStatus.REJECTED;
        this.approvedBy = null;
        this.approvedAt = null;
        this.rejectionReason = reason.trim();
    }

    public void publish(OffsetDateTime now) {
        if (status != ReportCardStatus.APPROVED) {
            throw new BusinessRuleViolationException("RESULTS_NOT_APPROVED", "Only approved results can be published.");
        }
        this.status = ReportCardStatus.PUBLISHED;
        this.publishedAt = now;
    }

    public boolean published() {
        return status == ReportCardStatus.PUBLISHED;
    }

    /** Writes (or replaces) the comment of a kind; an empty text removes it. */
    public void comment(CommentType type, UUID subjectId, String text, UUID employeeId, UUID userId, OffsetDateTime now) {
        requireNotPublished();
        if (type == CommentType.SUBJECT_TEACHER && subjectId == null) {
            throw new BusinessRuleViolationException("SUBJECT_REQUIRED", "A subject teacher comment names its subject.");
        }
        UUID subject = type == CommentType.SUBJECT_TEACHER ? subjectId : null;
        Optional<ReportCardComment> existing = comments.stream()
                .filter(c -> c.getType() == type && Objects.equals(c.getSubjectId(), subject)).findFirst();
        if (text == null || text.isBlank()) {
            existing.ifPresent(comments::remove);
            return;
        }
        if (text.trim().length() > 1000) {
            throw new BusinessRuleViolationException("COMMENT_TOO_LONG", "A comment can have at most 1000 characters.");
        }
        if (existing.isPresent()) {
            existing.get().change(text.trim(), employeeId, userId, now);
        } else {
            comments.add(new ReportCardComment(this, type, subject, text.trim(), employeeId, userId, now));
        }
    }

    public Optional<String> commentOf(CommentType type) {
        return comments.stream().filter(c -> c.getType() == type && c.getSubjectId() == null)
                .map(ReportCardComment::getText).findFirst();
    }

    private void requireNotPublished() {
        if (status == ReportCardStatus.PUBLISHED) {
            throw new BusinessRuleViolationException("RESULTS_PUBLISHED", "Published results cannot change.");
        }
    }
}
