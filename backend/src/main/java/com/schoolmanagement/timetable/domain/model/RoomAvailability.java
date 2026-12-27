package com.schoolmanagement.timetable.domain.model;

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

/** Marks a classroom available or not in a period of a day (e.g. the hall is used for assembly on Monday). */
@Entity
@Table(schema = "timetable", name = "room_availability")
@AttributeOverride(name = "id", column = @Column(name = "availability_id"))
@Getter
public class RoomAvailability extends BaseEntity implements SchoolScoped {

    @Column(name = "classroom_id", nullable = false, updatable = false)
    private UUID classroomId;

    @Column(name = "day_of_week", nullable = false, updatable = false)
    private short dayOfWeek;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false, updatable = false)
    private Period period;

    @Column(name = "is_available", nullable = false)
    private boolean available;

    protected RoomAvailability() {
    }

    public RoomAvailability(UUID classroomId, int dayOfWeek, Period period, boolean available) {
        this.classroomId = classroomId;
        this.dayOfWeek = (short) dayOfWeek;
        this.period = period;
        this.available = available;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    @Override
    public UUID owningSchoolId() {
        return period.getSchoolId();
    }
}
