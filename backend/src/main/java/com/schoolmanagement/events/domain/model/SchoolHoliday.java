package com.schoolmanagement.events.domain.model;

import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.LocalDate;

/** A public or school holiday (no classes). */
@Entity
@Table(schema = "events", name = "school_holidays")
@AttributeOverride(name = "id", column = @Column(name = "holiday_id"))
@Getter
public class SchoolHoliday extends TenantOwnedEntity {

    @Column(name = "holiday_name", nullable = false)
    private String name;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    protected SchoolHoliday() {
    }

    public SchoolHoliday(String name, LocalDate startDate, LocalDate endDate) {
        update(name, startDate, endDate);
    }

    public void update(String name, LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new BusinessRuleViolationException("HOLIDAY_DATES", "The holiday ends before it starts.");
        }
        this.name = name.trim();
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
