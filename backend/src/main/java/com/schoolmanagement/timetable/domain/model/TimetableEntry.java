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

import java.util.UUID;

/** One class taught one subject by one teacher in one period of a day. A double lesson is two entries. */
@Entity
@Table(schema = "timetable", name = "timetable_entries")
@AttributeOverride(name = "id", column = @Column(name = "entry_id"))
@AuditedEntity
@Getter
public class TimetableEntry extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false, updatable = false)
    private TimetableVersion version;

    @Column(name = "class_id", nullable = false)
    private UUID classId;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(name = "teacher_id", nullable = false)
    private UUID teacherId;

    @Column(name = "classroom_id")
    private UUID classroomId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private Period period;

    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    protected TimetableEntry() {
    }

    public TimetableEntry(TimetableVersion version, UUID classId, UUID subjectId, UUID teacherId, UUID classroomId,
                          Period period, int dayOfWeek) {
        this.version = version;
        this.classId = classId;
        this.subjectId = subjectId;
        this.teacherId = teacherId;
        this.classroomId = classroomId;
        this.period = period;
        this.dayOfWeek = (short) dayOfWeek;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public void move(int newDay, Period newPeriod, UUID newClassroomId, UUID newTeacherId) {
        this.dayOfWeek = (short) newDay;
        this.period = newPeriod;
        this.classroomId = newClassroomId;
        if (newTeacherId != null) {
            this.teacherId = newTeacherId;
        }
    }

    @Override
    public UUID owningSchoolId() {
        return version.getSchoolId();
    }
}
