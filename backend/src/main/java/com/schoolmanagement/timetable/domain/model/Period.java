package com.schoolmanagement.timetable.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalTime;
import java.util.UUID;

/**
 * A period of the school day. {@code levelId} null = the school-wide day; an education level (e.g. pre-primary)
 * may have its own shorter day. Breaks are part of the day but never get lessons.
 */
@Entity
@Table(schema = "timetable", name = "periods")
@AttributeOverride(name = "id", column = @Column(name = "period_id"))
@AuditedEntity
@Getter
public class Period extends TenantOwnedEntity {

    @Column(name = "level_id", updatable = false)
    private UUID levelId;

    @Column(name = "period_name", nullable = false)
    private String name;

    @Column(name = "sequence_number", nullable = false)
    private short sequenceNumber;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "is_break", nullable = false)
    private boolean breakPeriod;

    protected Period() {
    }

    public Period(UUID levelId, String name, int sequenceNumber, LocalTime startTime, LocalTime endTime, boolean breakPeriod) {
        this.levelId = levelId;
        update(name, sequenceNumber, startTime, endTime, breakPeriod);
    }

    public void update(String newName, int newSequence, LocalTime newStart, LocalTime newEnd, boolean newBreak) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 50) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A period name of up to 50 characters is required.");
        }
        if (newSequence < 1 || newSequence > 30) {
            throw new BusinessRuleViolationException("PERIOD_SEQUENCE", "The order must be between 1 and 30.");
        }
        if (newStart == null || newEnd == null || !newEnd.isAfter(newStart)) {
            throw new BusinessRuleViolationException("PERIOD_TIMES", "The period must end after it starts.");
        }
        this.name = newName.trim();
        this.sequenceNumber = (short) newSequence;
        this.startTime = newStart;
        this.endTime = newEnd;
        this.breakPeriod = newBreak;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public boolean overlaps(Period other) {
        return startTime.isBefore(other.endTime) && other.startTime.isBefore(endTime);
    }
}
