package com.schoolmanagement.academics.domain.model;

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

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(schema = "academics", name = "academic_calendar_items")
@AttributeOverride(name = "id", column = @Column(name = "item_id"))
@AuditedEntity
@Getter
public class AcademicCalendarItem extends BaseEntity implements SchoolScoped {

    public enum ActivityType {
        OPENING,
        MIDTERM_BREAK,
        EXAMS,
        CLOSING,
        HOLIDAY,
        SPORTS,
        MEETING,
        OTHER
    }

    public record Details(UUID termId, String title, LocalDate startDate, LocalDate endDate, ActivityType activityType) {
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "calendar_id", nullable = false, updatable = false)
    private AcademicCalendar calendar;

    @Column(name = "term_id")
    private UUID termId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false)
    private ActivityType activityType;

    protected AcademicCalendarItem() {
    }

    AcademicCalendarItem(AcademicCalendar calendar, Details details) {
        this.calendar = calendar;
        update(details);
    }

    public void update(Details d) {
        if (d.title() == null || d.title().isBlank() || d.title().trim().length() > 200) {
            throw new BusinessRuleViolationException("TITLE_REQUIRED", "A title of up to 200 characters is required.");
        }
        if (d.startDate() == null) {
            throw new BusinessRuleViolationException("START_DATE_REQUIRED", "A start date is required.");
        }
        if (d.endDate() != null && d.endDate().isBefore(d.startDate())) {
            throw new BusinessRuleViolationException("END_BEFORE_START", "The end date is before the start date.");
        }
        this.termId = d.termId();
        this.title = d.title().trim();
        this.startDate = d.startDate();
        this.endDate = d.endDate();
        this.activityType = d.activityType() == null ? ActivityType.OTHER : d.activityType();
    }

    public void checkInside(LocalDate yearStart, LocalDate yearEnd) {
        LocalDate end = endDate == null ? startDate : endDate;
        if (startDate.isBefore(yearStart) || end.isAfter(yearEnd)) {
            throw new BusinessRuleViolationException("ITEM_OUTSIDE_YEAR", "Calendar items must lie inside the academic year.");
        }
    }

    @Override
    public UUID owningSchoolId() {
        return calendar.getSchoolId();
    }
}
