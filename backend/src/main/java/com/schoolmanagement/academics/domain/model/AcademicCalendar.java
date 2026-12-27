package com.schoolmanagement.academics.domain.model;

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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The school's calendar of activities for an academic year (opening, mid-term break, exams, closing ...). */
@Entity
@Table(schema = "academics", name = "academic_calendars")
@AttributeOverride(name = "id", column = @Column(name = "calendar_id"))
@AuditedEntity
@Getter
public class AcademicCalendar extends TenantOwnedEntity {

    public enum Status {
        DRAFT,
        PUBLISHED
    }

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "calendar_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @OneToMany(mappedBy = "calendar", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("startDate")
    private List<AcademicCalendarItem> items = new ArrayList<>();

    protected AcademicCalendar() {
    }

    public AcademicCalendar(UUID academicYearId, String name) {
        this.academicYearId = academicYearId;
        this.status = Status.DRAFT;
        rename(name);
    }

    public void rename(String newName) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A calendar name of up to 150 characters is required.");
        }
        this.name = newName.trim();
    }

    public void publish() {
        this.status = Status.PUBLISHED;
    }

    public void unpublish() {
        this.status = Status.DRAFT;
    }

    /** Adds an item that must lie inside the academic year. */
    public AcademicCalendarItem addItem(AcademicCalendarItem.Details details, LocalDate yearStart, LocalDate yearEnd) {
        AcademicCalendarItem item = new AcademicCalendarItem(this, details);
        item.checkInside(yearStart, yearEnd);
        items.add(item);
        return item;
    }

    public void removeItem(UUID itemId) {
        if (!items.removeIf(item -> itemId.equals(item.getId()))) {
            throw new BusinessRuleViolationException("ITEM_NOT_FOUND", "The calendar item does not exist.");
        }
    }
}
