package com.schoolmanagement.timetable.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.UUID;

/** A change to one lesson on one date: the teacher is absent and (optionally) a replacement teacher covers it. */
@Entity
@Table(schema = "timetable", name = "timetable_exceptions")
@AttributeOverride(name = "id", column = @Column(name = "exception_id"))
@AuditedEntity
@Getter
public class TimetableException extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entry_id", nullable = false, updatable = false)
    private TimetableEntry entry;

    @Column(name = "exception_date", nullable = false, updatable = false)
    private LocalDate date;

    @Column(name = "reason")
    private String reason;

    @Column(name = "replacement_teacher_id")
    private UUID replacementTeacherId;

    protected TimetableException() {
    }

    public TimetableException(TimetableEntry entry, LocalDate date, String reason, UUID replacementTeacherId) {
        this.entry = entry;
        this.date = date;
        this.reason = reason == null || reason.isBlank() ? null : reason.trim();
        this.replacementTeacherId = replacementTeacherId;
    }

    @Override
    public UUID owningSchoolId() {
        return entry.getVersion().getSchoolId();
    }
}
