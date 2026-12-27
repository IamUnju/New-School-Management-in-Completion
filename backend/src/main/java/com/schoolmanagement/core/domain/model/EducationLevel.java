package com.schoolmanagement.core.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Pre-primary, Primary, Ordinary Secondary, Advanced Secondary, with their grade levels. */
@Entity
@Table(schema = "core", name = "education_levels")
@AttributeOverride(name = "id", column = @Column(name = "level_id"))
@AuditedEntity
@Getter
public class EducationLevel extends TenantOwnedEntity {

    @Column(name = "level_name", nullable = false)
    private String name;

    @Column(name = "level_code", nullable = false)
    private String code;

    @Column(name = "sequence_number", nullable = false)
    private short sequenceNumber;

    @OneToMany(mappedBy = "level", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequenceNumber")
    private List<GradeLevel> gradeLevels = new ArrayList<>();

    protected EducationLevel() {
    }

    public EducationLevel(String name, String code, int sequenceNumber) {
        this.code = normalizeCode(code);
        update(name, sequenceNumber);
    }

    public void update(String newName, int newSequence) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Level name is required");
        }
        this.name = newName.trim();
        this.sequenceNumber = (short) newSequence;
    }

    public GradeLevel addGradeLevel(String gradeName, String gradeCode, int sequence) {
        GradeLevel grade = new GradeLevel(this, gradeName, gradeCode, sequence);
        gradeLevels.add(grade);
        return grade;
    }

    public List<GradeLevel> getGradeLevels() {
        return Collections.unmodifiableList(gradeLevels);
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    static String normalizeCode(String code) {
        if (code == null || !code.trim().matches("[A-Za-z0-9_]{1,30}")) {
            throw new IllegalArgumentException("Code must be 1–30 letters, digits or underscores");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
