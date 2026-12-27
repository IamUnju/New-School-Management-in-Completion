package com.schoolmanagement.students.domain.model;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Allergy, condition, vaccination ... Visible only with STUDENT_MEDICAL_VIEW. */
@Entity
@Table(schema = "students", name = "student_medical_records")
@AttributeOverride(name = "id", column = @Column(name = "medical_record_id"))
@AuditedEntity
@Getter
public class StudentMedicalRecord extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_type", nullable = false)
    private MedicalRecordType recordType;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private OffsetDateTime recordedAt;

    protected StudentMedicalRecord() {
    }

    public StudentMedicalRecord(Student student, MedicalRecordType recordType, String description) {
        this.student = student;
        update(recordType, description);
    }

    public void update(MedicalRecordType newType, String newDescription) {
        if (newDescription == null || newDescription.isBlank()) {
            throw new BusinessRuleViolationException("DESCRIPTION_REQUIRED", "A description is required.");
        }
        this.recordType = newType == null ? MedicalRecordType.OTHER : newType;
        this.description = newDescription.trim();
    }

    @PrePersist
    void prePersistMedical() {
        if (recordedAt == null) {
            recordedAt = OffsetDateTime.now();
        }
    }

    @Override
    public UUID owningSchoolId() {
        return student.getSchoolId();
    }
}
