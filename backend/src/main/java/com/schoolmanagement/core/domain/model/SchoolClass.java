package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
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

import java.util.UUID;

/** A class for one academic year: grade level + stream (e.g. Form 1A 2027), with a class teacher. */
@Entity
@Table(schema = "core", name = "classes")
@AttributeOverride(name = "id", column = @Column(name = "class_id"))
@AuditedEntity
@Getter
public class SchoolClass extends TenantOwnedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grade_level_id", nullable = false, updatable = false)
    private GradeLevel gradeLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stream_id", updatable = false)
    private Stream stream;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false, updatable = false)
    private AcademicYear academicYear;

    /** hr.employees id (validated against HR once the HR module exists, Phase 3). */
    @Column(name = "class_teacher_id")
    private UUID classTeacherId;

    @Column(name = "class_name", nullable = false)
    private String name;

    @Column(name = "capacity")
    private Short capacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    protected SchoolClass() {
    }

    public SchoolClass(AcademicYear academicYear, GradeLevel gradeLevel, Stream stream, String name, Integer capacity,
                       UUID classTeacherId) {
        if (academicYear.getStatus() == CalendarStatus.CLOSED) {
            throw new BusinessRuleViolationException("YEAR_CLOSED", "Classes cannot be added to a closed year.");
        }
        this.academicYear = academicYear;
        this.gradeLevel = gradeLevel;
        this.stream = stream;
        this.status = Status.ACTIVE;
        update(name == null || name.isBlank() ? defaultName(gradeLevel, stream) : name, capacity, classTeacherId);
    }

    /**
     * "Form 1" + "A" → "Form 1A"; "Standard 7" + "B" → "Standard 7B"; "Baby Class" + "A" → "Baby Class A";
     * "Form 1" + "Blue" → "Form 1 Blue". The space is dropped only for a short stream after a grade number.
     */
    public static String defaultName(GradeLevel gradeLevel, Stream stream) {
        return defaultName(gradeLevel.getName(), stream == null ? null : stream.getName());
    }

    public static String defaultName(String gradeName, String streamName) {
        if (streamName == null || streamName.isBlank()) {
            return gradeName;
        }
        boolean attach = streamName.length() <= 2 && !gradeName.isEmpty()
                && Character.isDigit(gradeName.charAt(gradeName.length() - 1));
        return gradeName + (attach ? "" : " ") + streamName;
    }

    public void update(String newName, Integer newCapacity, UUID newClassTeacherId) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Class name is required");
        }
        if (newCapacity != null && (newCapacity < 1 || newCapacity > 500)) {
            throw new BusinessRuleViolationException("CLASS_CAPACITY", "Capacity must be between 1 and 500.");
        }
        this.name = newName.trim();
        this.capacity = newCapacity == null ? null : newCapacity.shortValue();
        this.classTeacherId = newClassTeacherId;
    }

    public void activate() {
        status = Status.ACTIVE;
    }

    public void deactivate() {
        status = Status.INACTIVE;
    }

    public Integer getCapacity() {
        return capacity == null ? null : capacity.intValue();
    }

    public enum Status {
        ACTIVE,
        INACTIVE
    }
}
