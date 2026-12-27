package com.schoolmanagement.academics.domain.model;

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

/** A subject of a grade level in a curriculum; compulsory subjects are taken by every student of the grade. */
@Entity
@Table(schema = "academics", name = "curriculum_subjects")
@AttributeOverride(name = "id", column = @Column(name = "curriculum_subject_id"))
@AuditedEntity
@Getter
public class CurriculumSubject extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "curriculum_id", nullable = false, updatable = false)
    private Curriculum curriculum;

    @Column(name = "grade_level_id", nullable = false, updatable = false)
    private UUID gradeLevelId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false, updatable = false)
    private Subject subject;

    @Column(name = "is_compulsory", nullable = false)
    private boolean compulsory;

    protected CurriculumSubject() {
    }

    CurriculumSubject(Curriculum curriculum, UUID gradeLevelId, Subject subject, boolean compulsory) {
        this.curriculum = curriculum;
        this.gradeLevelId = gradeLevelId;
        this.subject = subject;
        this.compulsory = compulsory;
    }

    void changeCompulsory(boolean value) {
        this.compulsory = value;
    }

    @Override
    public UUID owningSchoolId() {
        return curriculum.getSchoolId();
    }
}
