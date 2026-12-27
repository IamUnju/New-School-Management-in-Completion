package com.schoolmanagement.timetable.domain.model;

import com.schoolmanagement.shared.domain.AuditedEntity;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.TenantOwnedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A timetable for a term: DRAFT (solver output, editable) → PUBLISHED (one per term) → ARCHIVED. */
@Entity
@Table(schema = "timetable", name = "timetable_versions")
@AttributeOverride(name = "id", column = @Column(name = "version_id"))
@AuditedEntity
@Getter
public class TimetableVersion extends TenantOwnedEntity {

    @Column(name = "academic_year_id", nullable = false, updatable = false)
    private UUID academicYearId;

    @Column(name = "term_id", updatable = false)
    private UUID termId;

    @Column(name = "version_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private VersionStatus status;

    @Column(name = "generated_at", nullable = false, updatable = false)
    private OffsetDateTime generatedAt;

    @Column(name = "solver_score")
    private String solverScore;

    @Column(name = "unassigned_lessons", nullable = false)
    private int unassignedLessons;

    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    protected TimetableVersion() {
    }

    public TimetableVersion(UUID academicYearId, UUID termId, String name, OffsetDateTime generatedAt) {
        this.academicYearId = academicYearId;
        this.termId = termId;
        this.generatedAt = generatedAt;
        this.status = VersionStatus.DRAFT;
        rename(name);
    }

    public void rename(String newName) {
        if (newName == null || newName.isBlank() || newName.trim().length() > 100) {
            throw new BusinessRuleViolationException("NAME_REQUIRED", "A version name of up to 100 characters is required.");
        }
        this.name = newName.trim();
    }

    public void recordSolverResult(String score, int unassigned) {
        this.solverScore = score;
        this.unassignedLessons = unassigned;
    }

    public void requireDraft() {
        if (status != VersionStatus.DRAFT) {
            throw new BusinessRuleViolationException("VERSION_NOT_DRAFT", "Only draft timetables can be edited.");
        }
    }

    public void publish(OffsetDateTime at) {
        requireDraft();
        this.status = VersionStatus.PUBLISHED;
        this.publishedAt = at;
    }

    public void archive() {
        this.status = VersionStatus.ARCHIVED;
    }
}
