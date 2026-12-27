package com.schoolmanagement.students.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BaseEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.SchoolScoped;
import com.schoolmanagement.shared.domain.SchoolTime;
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

/** A disciplinary incident and the action taken. */
@Entity
@Table(schema = "students", name = "student_disciplinary_records")
@AttributeOverride(name = "id", column = @Column(name = "record_id"))
@AuditedEntity
@Getter
public class DisciplinaryRecord extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(name = "incident_date", nullable = false)
    private LocalDate incidentDate;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "action_taken")
    private String actionTaken;

    protected DisciplinaryRecord() {
    }

    public DisciplinaryRecord(Student student, LocalDate incidentDate, String description, String actionTaken) {
        this.student = student;
        update(incidentDate, description, actionTaken);
    }

    public void update(LocalDate newDate, String newDescription, String newAction) {
        if (newDate == null || newDate.isAfter(SchoolTime.today().plusDays(1))) {
            throw new BusinessRuleViolationException("INCIDENT_DATE", "The incident date cannot be in the future.");
        }
        if (newDescription == null || newDescription.isBlank()) {
            throw new BusinessRuleViolationException("DESCRIPTION_REQUIRED", "A description is required.");
        }
        this.incidentDate = newDate;
        this.description = newDescription.trim();
        this.actionTaken = Student.blankToNull(newAction);
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
