package com.schoolmanagement.hr.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.UUID;

/** Teaching details of an employee; {@code maxPeriodsPerWeek} limits the timetable load. */
@Entity
@Table(schema = "hr", name = "teacher_profiles")
@AttributeOverride(name = "id", column = @Column(name = "teacher_profile_id"))
@AuditedEntity
@Getter
public class TeacherProfile extends BaseEntity implements SchoolScoped {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false)
    private Employee employee;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "specialization")
    private String specialization;

    @Column(name = "max_periods_per_week")
    private Short maxPeriodsPerWeek;

    protected TeacherProfile() {
    }

    TeacherProfile(Employee employee) {
        this.employee = employee;
    }

    void update(String newRegistrationNumber, String newSpecialization, Integer newMax) {
        if (newMax != null && (newMax < 1 || newMax > 60)) {
            throw new BusinessRuleViolationException("MAX_PERIODS", "Maximum periods per week must be between 1 and 60.");
        }
        this.registrationNumber = Employee.blank(newRegistrationNumber);
        this.specialization = Employee.blank(newSpecialization);
        this.maxPeriodsPerWeek = newMax == null ? null : newMax.shortValue();
    }

    public Integer getMaxPeriodsPerWeek() {
        return maxPeriodsPerWeek == null ? null : maxPeriodsPerWeek.intValue();
    }

    @Override
    public UUID owningSchoolId() {
        return employee.getSchoolId();
    }
}
