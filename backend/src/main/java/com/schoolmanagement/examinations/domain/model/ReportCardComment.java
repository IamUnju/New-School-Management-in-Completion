package com.schoolmanagement.examinations.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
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

/** A class teacher, head teacher or subject teacher comment on a report card. */
@Entity
@Table(schema = "examinations", name = "report_card_comments")
@AttributeOverride(name = "id", column = @Column(name = "comment_id"))
@Getter
public class ReportCardComment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "report_card_id", nullable = false, updatable = false)
    private ReportCard reportCard;

    @Enumerated(EnumType.STRING)
    @Column(name = "comment_type", nullable = false, updatable = false)
    private CommentType type;

    @Column(name = "subject_id", updatable = false)
    private UUID subjectId;

    @Column(name = "comment_text", nullable = false)
    private String text;

    @Column(name = "employee_id")
    private UUID employeeId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ReportCardComment() {
    }

    ReportCardComment(ReportCard reportCard, CommentType type, UUID subjectId, String text, UUID employeeId, UUID userId,
                      OffsetDateTime now) {
        this.reportCard = reportCard;
        this.type = type;
        this.subjectId = subjectId;
        change(text, employeeId, userId, now);
    }

    void change(String newText, UUID employee, UUID user, OffsetDateTime now) {
        this.text = newText;
        this.employeeId = employee;
        this.userId = user;
        this.updatedAt = now;
    }
}
