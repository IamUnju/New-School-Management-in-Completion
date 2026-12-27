package com.schoolmanagement.academics.domain.model;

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

@Entity
@Table(schema = "academics", name = "curriculum_levels")
@AttributeOverride(name = "id", column = @Column(name = "curriculum_level_id"))
@Getter
public class CurriculumLevel extends BaseEntity implements SchoolScoped {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "curriculum_id", nullable = false, updatable = false)
    private Curriculum curriculum;

    @Column(name = "level_id", nullable = false, updatable = false)
    private UUID levelId;

    protected CurriculumLevel() {
    }

    CurriculumLevel(Curriculum curriculum, UUID levelId) {
        this.curriculum = curriculum;
        this.levelId = levelId;
    }

    @Override
    public UUID owningSchoolId() {
        return curriculum.getSchoolId();
    }
}
