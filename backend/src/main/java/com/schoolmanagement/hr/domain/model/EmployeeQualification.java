package com.schoolmanagement.hr.domain.model;

import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Year;

/** A certificate, diploma or degree of an employee. */
@Entity
@Table(schema = "hr", name = "employee_qualifications")
@AttributeOverride(name = "id", column = @Column(name = "qualification_id"))
@Getter
public class EmployeeQualification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false)
    private Employee employee;

    @Column(name = "qualification_name", nullable = false)
    private String name;

    @Column(name = "qualification_level")
    private String level;

    @Column(name = "institution")
    private String institution;

    @Column(name = "completion_year")
    private Short completionYear;

    protected EmployeeQualification() {
    }

    public EmployeeQualification(Employee employee, String name, String level, String institution, Integer year) {
        if (name == null || name.isBlank() || name.trim().length() > 150) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "The qualification name is required (max 150 characters).");
        }
        if (year != null && (year < 1950 || year > Year.now().getValue() + 1)) {
            throw new BusinessRuleViolationException("INVALID_YEAR", "The completion year is not valid.");
        }
        this.employee = employee;
        this.name = name.trim();
        this.level = level == null || level.isBlank() ? null : level.trim();
        this.institution = institution == null || institution.isBlank() ? null : institution.trim();
        this.completionYear = year == null ? null : year.shortValue();
    }
}
