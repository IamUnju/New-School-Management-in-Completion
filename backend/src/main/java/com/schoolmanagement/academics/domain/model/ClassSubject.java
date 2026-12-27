package com.schoolmanagement.academics.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/**
 * A subject taught to a class in an academic year, with its weekly load: periods per week, how many of those
 * are double periods (two consecutive periods, e.g. practicals) and the room type it needs (LAB ...).
 * Reached through its subject for tenancy (the table has no school_id).
 */
@Entity
@Table(schema = "academics", name = "class_subjects")
@AttributeOverride(name = "id", column = @Column(name = "class_subject_id"))
@AuditedEntity
@Getter
public class ClassSubject extends BaseEntity implements SchoolScoped {

    @Column(name = "class_id", nullable = false, updatable = false)
    private UUID classId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false, updatable = false)
    private Subject subject;

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "periods_per_week", nullable = false)
    private short periodsPerWeek;

    @Column(name = "double_periods", nullable = false)
    private short doublePeriods;

    @Column(name = "requires_room_type")
    private String requiresRoomType;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected ClassSubject() {
    }

    public ClassSubject(UUID classId, Subject subject, UUID academicYearId, int periodsPerWeek, int doublePeriods,
                        String requiresRoomType) {
        this.classId = classId;
        this.subject = subject;
        this.academicYearId = academicYearId;
        this.active = true;
        changeLoad(periodsPerWeek, doublePeriods, requiresRoomType);
    }

    /** {@code doublePeriods} is the number of double lessons; each uses two of the weekly periods. */
    public void changeLoad(int newPeriodsPerWeek, int newDoublePeriods, String newRoomType) {
        if (newPeriodsPerWeek < 1 || newPeriodsPerWeek > 20) {
            throw new BusinessRuleViolationException("PERIODS_PER_WEEK", "Periods per week must be between 1 and 20.");
        }
        if (newDoublePeriods < 0 || newDoublePeriods * 2 > newPeriodsPerWeek) {
            throw new BusinessRuleViolationException("DOUBLE_PERIODS",
                    "Double periods use two periods each, so at most half of the weekly periods can be doubles.");
        }
        this.periodsPerWeek = (short) newPeriodsPerWeek;
        this.doublePeriods = (short) newDoublePeriods;
        this.requiresRoomType = newRoomType == null || newRoomType.isBlank() ? null : newRoomType.trim();
    }

    public int getPeriodsPerWeek() {
        return periodsPerWeek;
    }

    public int getDoublePeriods() {
        return doublePeriods;
    }

    /** Lessons per week: each double counts as one lesson of length 2. */
    public int singleLessons() {
        return periodsPerWeek - 2 * doublePeriods;
    }

    public void setActive(boolean value) {
        this.active = value;
    }

    @Override
    public UUID owningSchoolId() {
        return subject.getSchoolId();
    }
}
