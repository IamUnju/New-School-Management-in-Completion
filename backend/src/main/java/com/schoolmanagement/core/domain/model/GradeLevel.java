package com.schoolmanagement.core.domain.model;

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

/**
 * Baby Class, Standard 1, Form 4 ... The code (e.g. F4) appears in examination numbers; the sequence
 * number orders all grades of the school and drives year-end promotion.
 */
@Entity
@Table(schema = "core", name = "grade_levels")
@AttributeOverride(name = "id", column = @Column(name = "grade_level_id"))
@AuditedEntity
@Getter
public class GradeLevel extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "level_id", nullable = false, updatable = false)
    private EducationLevel level;

    @Column(name = "grade_name", nullable = false)
    private String name;

    @Column(name = "grade_code", nullable = false)
    private String code;

    @Column(name = "sequence_number", nullable = false)
    private short sequenceNumber;

    protected GradeLevel() {
    }

    GradeLevel(EducationLevel level, String name, String code, int sequenceNumber) {
        this.level = level;
        update(name, code, sequenceNumber);
    }

    public void update(String newName, String newCode, int newSequence) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Grade name is required");
        }
        if (newSequence < 1) {
            throw new IllegalArgumentException("Sequence number must be positive");
        }
        this.name = newName.trim();
        this.code = EducationLevel.normalizeCode(newCode);
        this.sequenceNumber = (short) newSequence;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    @Override
    public UUID owningSchoolId() {
        return level.getSchoolId();
    }
}
